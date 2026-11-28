package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.sophia.slate_work.SlateWork;

public final class BlockBreakLociEntity extends HexBlockEntity {
    private ItemEnchantments enchantments = ItemEnchantments.EMPTY;

    public BlockBreakLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.EXTRACTOR_ENTITY.get(), pos, state);
    }

    public ItemEnchantments enchantments() {
        return enchantments;
    }

    @Override
    protected void loadModData(ValueInput input) {
        enchantments = input.read("enchantments", ItemEnchantments.CODEC).orElse(ItemEnchantments.EMPTY);
    }

    @Override
    protected void saveModData(ValueOutput output) {
        output.store("enchantments", ItemEnchantments.CODEC, enchantments);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        enchantments = input.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        setChanged();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder output) {
        super.collectImplicitComponents(output);
        if (!enchantments.isEmpty()) output.set(DataComponents.ENCHANTMENTS, enchantments);
    }
}
