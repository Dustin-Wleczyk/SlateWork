package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.sophia.slate_work.SlateWork;

import java.util.ArrayList;
import java.util.function.Predicate;

public final class HotbarLociEntity extends HexBlockEntity {
    public static final int SLOT_COUNT = 6;

    private final SimpleContainer items = new SimpleContainer(SLOT_COUNT) {
        @Override public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(HotbarLociEntity.this, player);
        }
        @Override public void setChanged() {
            super.setChanged();
            sync();
        }
    };
    private int selected;

    public HotbarLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.HOTBAR_ENTITY.get(), pos, state);
    }

    public Container items() { return items; }
    public int selected() { return selected; }
    public ItemStack selectedStack() { return items.getItem(selected); }

    public void select(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) throw new IllegalArgumentException("Invalid hotbar slot " + slot);
        if (selected != slot) {
            selected = slot;
            sync();
        }
    }

    public ArrayList<ItemStack> orderedStacks() {
        var ordered = new ArrayList<ItemStack>(SLOT_COUNT);
        for (int offset = 0; offset < SLOT_COUNT; offset++) ordered.add(items.getItem((selected + offset) % SLOT_COUNT));
        return ordered;
    }

    public boolean replace(Predicate<ItemStack> matches, ItemStack replacement) {
        for (int offset = 0; offset < SLOT_COUNT; offset++) {
            int slot = (selected + offset) % SLOT_COUNT;
            if (matches.test(items.getItem(slot))) {
                items.setItem(slot, replacement);
                return true;
            }
        }
        return false;
    }

    public ResourceHandler<ItemResource> storage() {
        return VanillaContainerWrapper.of(items);
    }

    @Override protected void saveModData(ValueOutput output) {
        ContainerHelper.saveAllItems(output, items.getItems());
        output.putInt("select", selected);
    }

    @Override protected void loadModData(ValueInput input) {
        selected = Math.floorMod(input.getIntOr("select", 0), SLOT_COUNT);
        items.getItems().clear();
        ContainerHelper.loadAllItems(input, items.getItems());
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel world) Containers.dropContents(world, pos, items);
    }
}
