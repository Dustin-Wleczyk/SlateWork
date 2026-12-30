package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.SlateWork;

public final class MacroLociEntity extends HexBlockEntity {
    private static final HexPattern DEFAULT_PATTERN = HexPattern.fromAngleString("qaq", HexDir.NORTH_EAST);
    private ItemStack focus = ItemStack.EMPTY;
    private HexPattern pattern = DEFAULT_PATTERN;

    public MacroLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.MACRO_ENTITY.get(), pos, state);
    }

    public ItemStack getFocus() { return focus.copy(); }
    public HexPattern getPattern() { return pattern; }

    public @Nullable Iota contents() {
        var holder = focus.getCapability(HexCapabilities.Item.IOTA);
        return holder == null ? null : holder.readIota();
    }

    public boolean canBind(Iota value) {
        var holder = focus.getCapability(HexCapabilities.Item.IOTA);
        return holder != null && holder.writeIota(value, true);
    }

    public void bind(Iota value, HexPattern drawing) {
        var holder = focus.getCapability(HexCapabilities.Item.IOTA);
        if (holder != null && holder.writeIota(value, false)) {
            pattern = drawing;
            sync();
        }
    }

    public ItemStack exchangeFocus(ItemStack incoming) {
        var previous = focus;
        focus = incoming;
        sync();
        return previous;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            var removed = focus;
            focus = ItemStack.EMPTY;
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), removed);
        }
    }

    @Override protected void loadModData(ValueInput input) {
        focus = input.read("the_slot", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        pattern = input.read("pattern", HexPattern.CODEC).orElse(DEFAULT_PATTERN);
    }

    @Override protected void saveModData(ValueOutput output) {
        if (!focus.isEmpty()) output.store("the_slot", ItemStack.CODEC, focus);
        output.store("pattern", HexPattern.CODEC, pattern);
    }
}
