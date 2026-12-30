package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.circles.ICircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.common.blocks.akashic.BlockAkashicRecord;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.sophia.slate_work.blocks.AkashicRecordLoci;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockAkashicRecord.class)
abstract class MixinAkashicLoci extends Block implements ICircleComponent {
    protected MixinAkashicLoci(Properties properties) {
        super(properties);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void slateWork$defaultInactive(Properties properties, CallbackInfo ci) {
        registerDefaultState(defaultBlockState().setValue(BlockCircleComponent.ENERGIZED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockCircleComponent.ENERGIZED);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
            BlockPos pos, BlockState state, ServerLevel world) {
        return AkashicRecordLoci.accept(image, env, incoming, pos, state, world, (BlockAkashicRecord) (Object) this, this);
    }

    @Override
    public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel world) {
        return true;
    }

    @Override
    public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public boolean isEnergized(BlockPos pos, BlockState state, Level world) {
        return state.getValue(BlockCircleComponent.ENERGIZED);
    }

    @Override
    public BlockState startEnergized(BlockPos pos, BlockState state, Level world) {
        var next = state.setValue(BlockCircleComponent.ENERGIZED, true);
        world.setBlockAndUpdate(pos, next);
        return next;
    }

    @Override
    public BlockState endEnergized(BlockPos pos, BlockState state, Level world) {
        var next = state.setValue(BlockCircleComponent.ENERGIZED, false);
        world.setBlockAndUpdate(pos, next);
        return next;
    }
}
