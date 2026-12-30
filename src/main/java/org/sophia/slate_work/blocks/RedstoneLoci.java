package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.common.lib.HexSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.mixins.CircleExecutionAccess;


import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class RedstoneLoci extends MountedLocus {
    public static final BooleanProperty RECEIVE = BooleanProperty.create("receive");
    private static final VoxelShape FLOOR = box(0, 0, 0, 16, 5, 16);
    private static final VoxelShape CEILING = box(0, 11, 0, 16, 16, 16);
    private static final VoxelShape NORTH = box(0, 0, 11, 16, 16, 16);
    private static final VoxelShape SOUTH = box(0, 0, 0, 16, 16, 5);
    private static final VoxelShape EAST = box(0, 0, 0, 5, 16, 16);
    private static final VoxelShape WEST = box(11, 0, 0, 16, 16, 16);

    public RedstoneLoci(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(RECEIVE, false).setValue(POWERED, false).setValue(POWER, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RECEIVE, POWERED, POWER);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var stack = image.getStack();
        int power;
        if (state.getValue(RECEIVE)) {
            power = world.getBestNeighborSignal(pos);
            stack = stack.appended(new DoubleIota(power));
        } else {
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
            if (!Double.isFinite(raw) || raw < 0 || raw > 15) {
                fakeThrowMishap(pos, state, image, env, MishapInvalidIota.of(value, 0, "double.between", 0, 15));
                return new ControlFlow.Stop();
            }
            power = (int) raw;
            stack = stack.dropRight(1);
        }
        var execution = env.getImpetus() == null ? null : env.getImpetus().getExecutionState();
        int duration = execution == null ? 10 : ((CircleExecutionAccess) execution).slateWorkTickSpeed();
        world.scheduleTick(pos, this, duration);
        updatePower(world, pos, state, state.setValue(POWERED, true).setValue(POWER, power));
        return continueFrom(image.copy(stack, image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents()),
            incoming, pos, state, world);
    }

    @Override protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED)) updatePower(world, pos, state, state.setValue(POWERED, false));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player,
                                                         BlockHitResult hit) {
        if (!world.isClientSide()) {
            updatePower(world, pos, state, state.cycle(RECEIVE).setValue(POWERED, false));
            world.playSound(null, pos, HexSounds.FLIGHT_FINISH.value(), SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block source,
                                              @Nullable Orientation orientation, boolean movedByPiston) {
        if (!world.isClientSide() && state.getValue(RECEIVE) && !state.getValue(POWERED)) {
            int input = world.getBestNeighborSignal(pos);
            if (input > 0 && input != state.getValue(POWER)) world.setBlock(pos, state.setValue(POWER, input), Block.UPDATE_CLIENTS);
        }
    }

    private void updatePower(Level world, BlockPos pos, BlockState before, BlockState after) {
        world.setBlockAndUpdate(pos, after);
        if (before.getValue(POWERED) != after.getValue(POWERED) || before.getValue(POWER) != after.getValue(POWER)) {
            world.updateNeighborsAt(pos.relative(after.getValue(FACING).getOpposite()), this);
        }
    }

    @Override protected boolean isSignalSource(BlockState state) { return true; }

    @Override protected int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) && state.getValue(FACING).getOpposite() != direction ? state.getValue(POWER) : 0;
    }

    @Override public int getAnalogOutputSignal(BlockState state, Level world, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean movedByPiston) {
        if (state.getValue(POWERED)) world.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), this);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR;
            case DOWN -> CEILING;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
        };
    }
}
