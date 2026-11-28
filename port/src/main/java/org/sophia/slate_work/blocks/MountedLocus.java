package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;

abstract class MountedLocus extends BlockCircleComponent implements SimpleWaterloggedBlock {
    protected MountedLocus(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP)
            .setValue(WATERLOGGED, false).setValue(ENERGIZED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, WATERLOGGED);
    }

    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) { return -0.4375f; }
    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int depth) { return state.getValue(FACING); }

    @Override public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel world) {
        return incoming != state.getValue(FACING).getOpposite();
    }

    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        var exits = EnumSet.allOf(Direction.class);
        exits.remove(state.getValue(FACING));
        return exits;
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var pos = ctx.getClickedPos();
        var level = ctx.getLevel();
        var fluid = level.getFluidState(pos);
        var state = defaultBlockState().setValue(WATERLOGGED, fluid.is(FluidTags.WATER) && fluid.isSource());
        if (ctx.getPlayer() == null) return state.canSurvive(level, pos) ? state : null;
        for (var direction : ctx.getNearestLookingDirections()) {
            var facing = direction.getAxis().isVertical() ? ctx.getNearestLookingVerticalDirection() : direction;
            var candidate = state.setValue(FACING, facing.getOpposite());
            if (candidate.canSurvive(level, pos)) return candidate;
        }
        return null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var normal = state.getValue(FACING);
        var support = pos.relative(normal.getOpposite());
        return world.getBlockState(support).isFaceSturdy(world, support, normal);
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks, BlockPos pos,
                                                Direction direction, BlockPos neighbor, BlockState neighborState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world));
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(world, pos)) {
            return state.getFluidState().createLegacyBlock();
        }
        return super.updateShape(state, world, ticks, pos, direction, neighbor, neighborState, random);
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    protected ControlFlow.Continue continueFrom(CastingImage image, Direction incoming, BlockPos pos,
                                                BlockState state, Level world) {
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(image, exits.stream().map(direction -> exitPositionFromDirection(pos, direction)).toList());
    }
}
