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

public final class MuteLoci extends MountedLocus {
    private static final VoxelShape UP = box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape DOWN = box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape EAST = box(0, 0, 0, 3, 16, 16);
    private static final VoxelShape WEST = box(13, 0, 0, 16, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 3);
    private static final VoxelShape NORTH = box(0, 0, 13, 16, 16, 16);

    public MuteLoci(Properties properties) { super(properties); }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var stack = image.getStack();
        if (stack.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        var top = stack.getLast();
        if (!(top instanceof DoubleIota number)) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(top, 0, "double"));
            return new ControlFlow.Stop();
        }
        double volume = number.getDouble();
        if (!(volume >= 0 && volume <= 1)) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.of(top, 0, "double.between", 0, 1));
            return new ControlFlow.Stop();
        }
        var next = image.copy(stack.init(), image.getParenCount(), image.getParenthesized(),
                image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents());
        return continueFrom(next.withComponent(SlateWork.CIRCLE_VOLUME.get(), volume), incoming, pos, state, world);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> UP;
            case DOWN -> DOWN;
            case EAST -> EAST;
            case WEST -> WEST;
            case SOUTH -> SOUTH;
            case NORTH -> NORTH;
        };
    }
}
