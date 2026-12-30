package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.SentinelLociEntity;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class SentinelLoci extends MountedLocus implements EntityBlock {
    private static final long WAKE_COST = MediaConstants.DUST_UNIT / 100;
    private static final VoxelShape UP = Shapes.or(BlockSlate.AABB_FLOOR, box(6, 1, 6, 10, 7, 10), box(1, 7, 1, 15, 9, 15));
    private static final VoxelShape DOWN = Shapes.or(BlockSlate.AABB_CEILING, box(6, 9, 6, 10, 15, 10), box(1, 7, 1, 15, 9, 15));
    private static final VoxelShape EAST = Shapes.or(BlockSlate.AABB_EAST_WALL, box(1, 6, 6, 7, 10, 9), box(7, 1, 1, 9, 15, 15));
    private static final VoxelShape WEST = Shapes.or(BlockSlate.AABB_WEST_WALL, box(9, 6, 6, 15, 10, 9), box(7, 1, 1, 9, 15, 15));
    private static final VoxelShape SOUTH = Shapes.or(BlockSlate.AABB_SOUTH_WALL, box(6, 6, 1, 9, 10, 7), box(1, 1, 7, 15, 15, 9));
    private static final VoxelShape NORTH = Shapes.or(BlockSlate.AABB_NORTH_WALL, box(6, 6, 9, 9, 10, 15), box(1, 1, 7, 15, 15, 9));

    public SentinelLoci(Properties properties) { super(properties); }
    @Override public SentinelLociEntity newBlockEntity(BlockPos pos, BlockState state) { return new SentinelLociEntity(pos, state); }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        if (!(world.getBlockEntity(pos) instanceof SentinelLociEntity)) return new ControlFlow.Stop();
        var type = SlateWork.SENTINEL_LOCI.get();
        var previous = image.getComponent(type);
        if (previous != null && previous.contains(pos)) return continueFrom(image, incoming, pos, state, world);
        if (env.extractMedia(WAKE_COST, true) > 0 || env.extractMedia(WAKE_COST, false) > 0) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughMedia(WAKE_COST));
            return new ControlFlow.Stop();
        }
        var positions = new ArrayList<>(previous == null ? List.<BlockPos>of() : previous);
        positions.add(pos.immutable());
        return continueFrom(image.withComponent(type, List.copyOf(positions)), incoming, pos, state, world);
    }

    public static List<SentinelLociEntity> active(CircleCastEnv circle, CastingImage image) {
        var positions = image.getComponent(SlateWork.SENTINEL_LOCI.get());
        if (positions == null) return List.of();
        var active = new ArrayList<SentinelLociEntity>(positions.size());
        var chunks = circle.getWorld().getChunkSource();
        for (var pos : positions) {
            var chunk = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null && chunk.getBlockEntities().get(pos) instanceof SentinelLociEntity cache && !cache.isRemoved()) {
                active.add(cache);
            }
        }
        return active;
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

    public record Range(CircleCastEnv circle) implements CastingEnvironmentComponent.IsVecInRange {
        private static final Key<Range> KEY = new Key<>() {};
        @Override public Key<Range> getKey() { return KEY; }

        @Override
        public boolean onIsVecInRange(Vec3 vec, boolean current) {
            if (current) return true;
            for (var cache : active(circle, circle.circleState().currentImage)) {
                if (vec.distanceToSqr(cache.getSentPos()) <= 16.0 + 1e-11) return true;
            }
            return false;
        }
    }
}
