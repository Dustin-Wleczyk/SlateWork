package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.blocks.entities.BroadcasterLociEntity;

import java.util.EnumSet;

public final class BroadcasterLoci extends BlockCircleComponent implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16), box(0, 3, 0, 4, 9, 4),
        box(12, 3, 0, 16, 9, 4), box(0, 3, 12, 4, 9, 16), box(12, 3, 12, 16, 9, 16),
        box(0, 9, 0, 16, 12, 16), box(7, 0, 7, 9, 9, 9));

    public BroadcasterLoci(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false));
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        if (!(world.getBlockEntity(pos) instanceof BroadcasterLociEntity door)) return new ControlFlow.Stop();
        var stack = image.getStack();
        if (stack.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        var value = stack.getLast();
        if (value.size() > 1) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.of(value, 0, "simpler_iota"));
            return new ControlFlow.Stop();
        }
        var trueName = MishapOthersName.getTrueNameMishapFromDatum(world, value, null);
        if (trueName != null) {
            fakeThrowMishap(pos, state, image, env, trueName);
            return new ControlFlow.Stop();
        }
        door.publish(world, value);
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(image.copy(stack.dropRight(1), image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents()),
            exits.stream().map(direction -> exitPositionFromDirection(pos, direction)).toList());
    }

    @Override public BroadcasterLociEntity newBlockEntity(BlockPos pos, BlockState state) { return new BroadcasterLociEntity(pos, state); }
    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int depth) { return Direction.UP; }
    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) { return 0; }
    @Override public boolean canEnterFromDirection(Direction direction, BlockPos pos, BlockState state, ServerLevel world) {
        return direction != Direction.DOWN;
    }
    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        var exits = EnumSet.allOf(Direction.class);
        exits.remove(Direction.UP);
        return exits;
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) { return SHAPE; }
}
