package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import at.petrak.hexcasting.common.lib.HexSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.sophia.slate_work.HotbarCasting;
import org.sophia.slate_work.casting.mishap.MishapNoSimulator;

import java.util.Map;

public final class DreamerLoci extends MountedLocus {
    public static final BooleanProperty VECTOR = BooleanProperty.create("is_optional");
    // The original property is true when the locus uses an item and false when it attacks.
    public static final BooleanProperty USE_ITEM = BooleanProperty.create("is_left_clicking");
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
        Direction.UP, Shapes.or(BlockSlate.AABB_FLOOR, box(1, 1, 1, 15, 6, 15), box(3, 6, 3, 13, 10, 13)),
        Direction.DOWN, Shapes.or(BlockSlate.AABB_CEILING, box(1, 10, 1, 15, 15, 15), box(3, 6, 3, 13, 10, 13)),
        Direction.NORTH, Shapes.or(BlockSlate.AABB_NORTH_WALL, box(1, 1, 10, 15, 15, 15), box(3, 3, 6, 13, 13, 10)),
        Direction.SOUTH, Shapes.or(BlockSlate.AABB_SOUTH_WALL, box(1, 1, 1, 15, 15, 6), box(3, 3, 6, 13, 13, 10)),
        Direction.WEST, Shapes.or(BlockSlate.AABB_WEST_WALL, box(10, 1, 1, 15, 15, 15), box(6, 3, 3, 10, 13, 13)),
        Direction.EAST, Shapes.or(BlockSlate.AABB_EAST_WALL, box(1, 1, 1, 6, 15, 15), box(6, 3, 3, 10, 13, 13)));

    public DreamerLoci(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(VECTOR, false).setValue(USE_ITEM, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VECTOR, USE_ITEM);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(BlockStateProperties.FACING));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            boolean changeVector = player.isShiftKeyDown();
            server.setBlockAndUpdate(pos, state.cycle(changeVector ? VECTOR : USE_ITEM));
            var sound = changeVector ? HexSounds.ABACUS_SHAKE : HexSounds.FLIGHT_FINISH;
            server.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
                                                    BlockPos pos, BlockState state, ServerLevel world) {
        var hotbar = HotbarCasting.active(env, image);
        if (hotbar == null) {
            fakeThrowMishap(pos, state, image, env, new MishapNoSimulator(pos));
            return new ControlFlow.Stop();
        }
        var direction = state.getValue(BlockStateProperties.FACING);
        if (state.getValue(VECTOR)) {
            if (image.getStack().isEmpty()) {
                fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
                return new ControlFlow.Stop();
            }
            var top = image.getStack().getLast();
            if (!(top instanceof Vec3Iota vector)) {
                fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(top, 0, "vector"));
                return new ControlFlow.Stop();
            }
            direction = axisDirection(vector.getVec3());
            if (direction == null) {
                fakeThrowMishap(pos, state, image, env, MishapInvalidIota.of(top, 0, "axis_vector_sw"));
                return new ControlFlow.Stop();
            }
        }
        DreamerUse.perform(world, env, pos, direction, state.getValue(USE_ITEM), hotbar);
        return continueFrom(image, incoming, pos, state, world);
    }

    private static @Nullable Direction axisDirection(Vec3 vector) {
        if (!Double.isFinite(vector.x) || !Double.isFinite(vector.y) || !Double.isFinite(vector.z)) return null;
        int axes = (vector.x == 0 ? 0 : 1) + (vector.y == 0 ? 0 : 1) + (vector.z == 0 ? 0 : 1);
        if (axes != 1) return null;
        if (vector.x != 0) return vector.x > 0 ? Direction.EAST : Direction.WEST;
        if (vector.y != 0) return vector.y > 0 ? Direction.UP : Direction.DOWN;
        return vector.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
