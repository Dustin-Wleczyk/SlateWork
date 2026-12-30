package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.SlateWork;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;

public final class StorageLocus extends BlockCircleComponent implements EntityBlock, SimpleWaterloggedBlock {
    private static final VoxelShape FLOOR = Shapes.or(BlockSlate.AABB_FLOOR,
            box(2, 1, 2, 14, 4, 14), box(4, 4, 4, 12, 7, 12), box(2, 7, 2, 14, 10, 14));
    private static final VoxelShape CEILING = Shapes.or(BlockSlate.AABB_CEILING,
            box(2, 12, 2, 14, 15, 14), box(4, 9, 4, 12, 12, 12), box(2, 6, 2, 14, 9, 14));
    private static final VoxelShape EAST = Shapes.or(BlockSlate.AABB_EAST_WALL,
            box(1, 2, 2, 4, 14, 14), box(4, 4, 4, 7, 12, 12), box(7, 2, 2, 10, 14, 14));
    private static final VoxelShape WEST = Shapes.or(BlockSlate.AABB_WEST_WALL,
            box(12, 2, 2, 15, 14, 14), box(9, 4, 4, 12, 12, 12), box(6, 2, 2, 9, 14, 14));
    private static final VoxelShape NORTH = Shapes.or(BlockSlate.AABB_NORTH_WALL,
            box(2, 2, 12, 14, 14, 15), box(4, 4, 9, 12, 12, 12), box(2, 2, 6, 14, 14, 9));
    private static final VoxelShape SOUTH = Shapes.or(BlockSlate.AABB_SOUTH_WALL,
            box(2, 2, 1, 14, 14, 4), box(4, 4, 4, 12, 12, 7), box(2, 2, 7, 14, 14, 10));

    public StorageLocus(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false).setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, WATERLOGGED);
    }

    @Override public StorageLocusEntity newBlockEntity(BlockPos pos, BlockState state) { return new StorageLocusEntity(pos, state); }
    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) { return 0.25F; }
    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int depth) { return state.getValue(FACING); }

    @Override
    public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel world) {
        return incoming != state.getValue(FACING).getOpposite();
    }

    @Override
    public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        var exits = EnumSet.allOf(Direction.class);
        exits.remove(state.getValue(FACING));
        return exits;
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var component = SlateWork.LOCI.get();
        var oldPositions = image.getComponent(component);
        var positions = new ArrayList<>(oldPositions == null ? List.<BlockPos>of() : oldPositions);
        positions.add(pos.immutable());
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(image.withComponent(component, List.copyOf(positions)),
                exits.stream().map(direction -> exitPositionFromDirection(pos, direction)).toList());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var pos = ctx.getClickedPos();
        var world = ctx.getLevel();
        var fluid = world.getFluidState(pos);
        var state = defaultBlockState().setValue(WATERLOGGED, fluid.is(FluidTags.WATER) && fluid.isSource());
        if (ctx.getPlayer() == null) return state.canSurvive(world, pos) ? state : null;
        for (var direction : ctx.getNearestLookingDirections()) {
            var facing = direction.getAxis().isVertical() ? ctx.getNearestLookingVerticalDirection() : direction;
            var candidate = state.setValue(FACING, facing.getOpposite());
            if (candidate.canSurvive(world, pos)) return candidate;
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
        var normal = state.getValue(FACING);
        var support = pos.relative(normal.getOpposite());
        return world.getBlockState(support).isFaceSturdy(world, support, normal);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighbour, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(world));
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(world, pos)) {
            return state.getFluidState().createLegacyBlock();
        }
        return super.updateShape(state, world, ticks, pos, direction, neighbour, neighbourState, random);
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.FACING)) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            case UP -> FLOOR;
            case DOWN -> CEILING;
        };
    }
}
