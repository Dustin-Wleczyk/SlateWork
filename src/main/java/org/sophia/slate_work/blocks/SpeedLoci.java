package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.SlateWork;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class SpeedLoci extends MountedLocus {
    private static final VoxelShape FLOOR = box(0, 0, 0, 16, 4, 16);
    private static final VoxelShape CEILING = box(0, 12, 0, 16, 16, 16);
    private static final VoxelShape EAST = box(0, 0, 0, 4, 16, 16);
    private static final VoxelShape WEST = box(12, 0, 0, 16, 16, 16);
    private static final VoxelShape NORTH = box(0, 0, 12, 16, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 4);

    public SpeedLoci(Properties properties) { super(properties); }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var stack = image.getStack();
        if (stack.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        var value = stack.getLast();
        if (!(value instanceof DoubleIota number)) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(value, 0, "double"));
            return new ControlFlow.Stop();
        }
        double raw = number.getDouble();
        long ticks = Math.round(raw);
        if (!Double.isFinite(raw) || ticks < -1 || ticks > Integer.MAX_VALUE
            || Math.abs(raw - ticks) > DoubleIota.TOLERANCE) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.of(value, 0, "int.between", -1, Integer.MAX_VALUE));
            return new ControlFlow.Stop();
        }
        var updated = image.copy(stack.dropRight(1), image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents())
            .withComponent(SlateWork.CIRCLE_DELAY.get(), (int) ticks);
        return continueFrom(updated, incoming, pos, state, world);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR;
            case DOWN -> CEILING;
            case EAST -> EAST;
            case WEST -> WEST;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
        };
    }
}
