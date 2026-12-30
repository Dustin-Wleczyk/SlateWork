package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.sophia.slate_work.SlateWork;

public final class SentinelLociEntity extends HexBlockEntity {
    private Vec3 sentPos;

    public SentinelLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.SENTINEL_ENTITY.get(), pos, state);
        sentPos = Vec3.atCenterOf(pos);
    }

    public Vec3 getSentPos() { return sentPos; }

    public void moveTo(Vec3 next) {
        if (next.equals(sentPos)) return;
        sentPos = next;
        sync();
    }

    @Override protected void loadModData(ValueInput input) {
        Vec3 center = Vec3.atCenterOf(getBlockPos());
        Vec3 saved = new Vec3(input.getDoubleOr("xSent", center.x), input.getDoubleOr("ySent", center.y),
                input.getDoubleOr("zSent", center.z));
        sentPos = Double.isFinite(saved.x) && Double.isFinite(saved.y) && Double.isFinite(saved.z) ? saved : center;
    }

    @Override protected void saveModData(ValueOutput output) {
        output.putDouble("xSent", sentPos.x);
        output.putDouble("ySent", sentPos.y);
        output.putDouble("zSent", sentPos.z);
    }
}
