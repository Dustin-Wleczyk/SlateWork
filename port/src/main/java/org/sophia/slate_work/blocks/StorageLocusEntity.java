package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.sophia.slate_work.SlateWork;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class StorageLocusEntity extends HexBlockEntity {
    private static final int SLOT_COUNT = 16;
    private static final int ORIGINAL_FABRIC_DATA_VERSION = 3955;
    private static final Slot EMPTY = new Slot(ItemResource.EMPTY, 0);
    private static final String UNREADABLE_STORAGE = "slate_work:unreadable_storage";
    private final Storage storage = new Storage();
    private final List<CompoundTag> unreadableStorage = new ArrayList<>();

    public StorageLocusEntity(BlockPos pos, BlockState state) {
        super(SlateWork.STORAGE_ENTITY.get(), pos, state);
    }

    public ResourceHandler<ItemResource> storage() {
        return storage;
    }

    public void replaceContents(List<Slot> contents, TransactionContext transaction) {
        if (contents.size() > SLOT_COUNT) throw new IllegalArgumentException("Too many vessel slots");
        storage.updateSnapshots(transaction);
        Arrays.fill(storage.slots, EMPTY);
        for (int slot = 0; slot < contents.size(); slot++) storage.slots[slot] = contents.get(slot);
    }

    @Override
    protected void loadModData(ValueInput input) {
        Arrays.fill(storage.slots, EMPTY);
        unreadableStorage.clear();
        input.listOrEmpty(UNREADABLE_STORAGE, CompoundTag.CODEC).forEach(unreadableStorage::add);
        var ops = input.lookup().createSerializationContext(NbtOps.INSTANCE);
        var originalRows = new ArrayList<CompoundTag>();
        for (var row : input.listOrEmpty("Items", CompoundTag.CODEC)) {
            var nativeSlot = SavedSlot.CODEC.parse(ops, row).result();
            if (nativeSlot.isPresent()) {
                storeLoadedSlot(nativeSlot.get(), row);
            } else {
                originalRows.add(row);
            }
        }
        for (var row : originalRows) {
            readFabricSlot(row, ops).ifPresentOrElse(
                slot -> storeLoadedSlot(slot, row), () -> unreadableStorage.add(row));
        }
    }

    private static Optional<SavedSlot> readFabricSlot(CompoundTag row, DynamicOps<Tag> ops) {
        var variant = row.getCompound("Item").orElse(null);
        if (variant == null) return Optional.empty();
        var item = variant.getString("item").orElse(null);
        if (item == null) return Optional.empty();

        // Fabric stores a variant separately from its long quantity. Give DFU an item stack with count one.
        var legacyStack = variant.copy();
        legacyStack.remove("item");
        legacyStack.putString("id", item);
        legacyStack.putInt("count", 1);
        var updated = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, legacyStack),
            ORIGINAL_FABRIC_DATA_VERSION, SharedConstants.getCurrentVersion().dataVersion().version()).getValue();
        var migrated = row.copy();
        migrated.put("Item", updated);
        return SavedSlot.CODEC.parse(ops, migrated).result();
    }

    private void storeLoadedSlot(SavedSlot slot, CompoundTag row) {
        if (storage.slots[slot.index].count > 0 || slot.resource.isEmpty()) {
            unreadableStorage.add(row);
        } else {
            storage.slots[slot.index] = new Slot(slot.resource, slot.count);
        }
    }

    @Override
    protected void saveModData(ValueOutput output) {
        var saved = new ArrayList<SavedSlot>();
        for (int i = 0; i < SLOT_COUNT; i++) {
            var slot = storage.slots[i];
            if (slot.count > 0) saved.add(new SavedSlot(i, slot.resource, slot.count));
        }
        output.store("Items", SavedSlot.CODEC.listOf(), saved);
        output.putBoolean("Empty", saved.isEmpty());
        if (!unreadableStorage.isEmpty()) {
            output.store(UNREADABLE_STORAGE, CompoundTag.CODEC.listOf(), unreadableStorage);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel world) {
            var stack = new ItemStack(SlateWork.STORAGE.get());
            var data = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
            saveCustomOnly(data);
            BlockItem.setBlockEntityData(stack, getType(), data);
            Block.popResource(world, pos, stack);
        }
    }

    public record Slot(ItemResource resource, long count) {}
    private record SavedSlot(int index, ItemResource resource, long count) {
        private static final Codec<SavedSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, SLOT_COUNT - 1).fieldOf("Slot").forGetter(SavedSlot::index),
            ItemResource.CODEC.fieldOf("Item").forGetter(SavedSlot::resource),
            Codec.LONG.validate(value -> value > 0
                ? DataResult.success(value)
                : DataResult.error(() -> "Storage count must be positive")).fieldOf("Count").forGetter(SavedSlot::count)
        ).apply(instance, SavedSlot::new));
    }

    private final class Storage extends SnapshotJournal<Slot[]> implements ResourceHandler<ItemResource> {
        private Slot[] slots = new Slot[SLOT_COUNT];

        private Storage() {
            Arrays.fill(slots, EMPTY);
        }

        @Override public int size() { return SLOT_COUNT; }
        @Override public ItemResource getResource(int index) { return slots[index].resource; }
        @Override public long getAmountAsLong(int index) { return slots[index].count; }
        @Override public long getCapacityAsLong(int index, ItemResource resource) { return isValid(index, resource) ? Long.MAX_VALUE : 0; }
        @Override public boolean isValid(int index, ItemResource resource) { return !resource.isEmpty(); }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            int empty = -1;
            for (int i = 0; i < slots.length; i++) {
                if (slots[i].resource.equals(resource)) return insert(i, resource, amount, transaction);
                if (empty == -1 && slots[i].count == 0) empty = i;
            }
            return empty == -1 ? 0 : insert(empty, resource, amount, transaction);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            var slot = slots[index];
            if (amount <= 0 || resource.isEmpty() || (slot.count > 0 && !resource.equals(slot.resource))) return 0;
            int moved = (int) Math.min(amount, Long.MAX_VALUE - slot.count);
            if (moved == 0) return 0;
            updateSnapshots(transaction);
            slots[index] = new Slot(resource, slot.count + moved);
            return moved;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            var slot = slots[index];
            if (amount <= 0 || slot.count == 0 || !resource.equals(slot.resource)) return 0;
            int moved = (int) Math.min(amount, slot.count);
            updateSnapshots(transaction);
            slots[index] = moved == slot.count ? EMPTY : new Slot(resource, slot.count - moved);
            return moved;
        }

        @Override protected Slot[] createSnapshot() { return slots.clone(); }
        @Override protected void revertToSnapshot(Slot[] snapshot) { slots = snapshot; }
        @Override protected void onRootCommit(Slot[] original) { sync(); }
    }
}
