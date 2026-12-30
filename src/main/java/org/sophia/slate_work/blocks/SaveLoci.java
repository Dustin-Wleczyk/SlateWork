package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.blocks.entities.SaveLociEntity;

import java.util.EnumSet;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.UP;

public final class SaveLoci extends BlockCircleComponent implements EntityBlock {
    private static final VoxelShape LOWER = Shapes.or(BlockSlate.AABB_FLOOR, box(1, 1, 1, 15, 16, 15));
    private static final VoxelShape UPPER = box(1, 0, 1, 15, 15, 15);

    public SaveLoci(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false).setValue(UP, false)
            .setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UP, HORIZONTAL_FACING);
    }

    public static BlockPos base(BlockState state, BlockPos pos) {
        return state.getValue(UP) ? pos.below() : pos;
    }

    @Override public @Nullable SaveLociEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(UP) ? null : new SaveLociEntity(pos, state);
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var upper = context.getClickedPos().above();
        var level = context.getLevel();
        if (level.isOutsideBuildHeight(upper) || !level.getBlockState(upper).isAir()) return null;
        var direction = context.getHorizontalDirection();
        var player = context.getPlayer();
        return defaultBlockState().setValue(HORIZONTAL_FACING, player == null || player.isShiftKeyDown()
            ? direction : direction.getOpposite());
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel && !state.getValue(UP) && level.getBlockState(pos.above()).isAir()) {
            level.setBlockAndUpdate(pos.above(), state.setValue(UP, true));
        }
    }

    @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean moved) {
        if (world.getBlockState(pos).is(this)) return;
        var other = state.getValue(UP) ? pos.below() : pos.above();
        if (isCounterpart(state, world.getBlockState(other))) {
            world.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    private boolean isCounterpart(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(UP) != state.getValue(UP)
            && other.getValue(HORIZONTAL_FACING) == state.getValue(HORIZONTAL_FACING);
    }

    @Override public Direction normalDir(BlockPos pos, BlockState state, Level level, int depth) { return Direction.UP; }
    @Override public float particleHeight(BlockPos pos, BlockState state, Level level) { return 0; }

    @Override public boolean canEnterFromDirection(Direction direction, BlockPos pos, BlockState state, ServerLevel world) {
        return direction != Direction.DOWN;
    }

    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level level) {
        return EnumSet.complementOf(EnumSet.of(Direction.UP));
    }

    @Override public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
                                                    BlockPos pos, BlockState state, ServerLevel world) {
        var other = state.getValue(UP) ? pos.below() : pos.above();
        if (!isCounterpart(state, world.getBlockState(other))
            || !(world.getBlockEntity(base(state, pos)) instanceof SaveLociEntity mainframe)) return new ControlFlow.Stop();
        var saved = mainframe.swap(image);
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(saved, exits.stream().map(dir -> exitPositionFromDirection(pos, dir)).toList());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(UP) ? UPPER : LOWER;
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
}
