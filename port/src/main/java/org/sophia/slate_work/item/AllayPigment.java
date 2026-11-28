package org.sophia.slate_work.item;

import at.petrak.hexcasting.api.addldata.ADPigment;
import at.petrak.hexcasting.api.item.PigmentItem;
import at.petrak.hexcasting.api.pigment.ColorProvider;
import java.util.UUID;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class AllayPigment extends Item implements PigmentItem {
    private static final int[] PALETTE = {0x6fe4d3, 0x2db6d0, 0xcfa0f3, 0xfecbe6};
    private static final Vec3 GRADIENT = new Vec3(0.1, 0.1, 0.1);
    private static final ColorProvider PROVIDER = new ColorProvider() {
        @Override
        protected int getRawColor(float time, Vec3 position) {
            return ADPigment.morphBetweenColors(PALETTE, GRADIENT, time / 70, position);
        }
    };

    public AllayPigment(Properties properties) {
        super(properties);
    }

    @Override
    public ColorProvider provideColor(ItemStack stack, UUID owner) {
        return PROVIDER;
    }
}
