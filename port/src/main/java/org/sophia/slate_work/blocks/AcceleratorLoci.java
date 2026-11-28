package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia;
import at.petrak.hexcasting.api.misc.MediaConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.SlateWork;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class AcceleratorLoci extends MountedLocus {
    private static final int BOOST = 13;
    private static final long BASE_COST = 2 * MediaConstants.DUST_UNIT;
    private static final VoxelShape FLOOR = Shapes.or(box(0, 0, 0, 16, 6, 16), box(1, 1, 1, 15, 11, 15));
    private static final VoxelShape CEILING = Shapes.or(box(0, 10, 0, 16, 16, 16), box(1, 5, 1, 15, 15, 15));
    private static final VoxelShape EAST = Shapes.or(box(0, 0, 0, 6, 16, 16), box(5, 1, 1, 11, 15, 15));
    private static final VoxelShape WEST = Shapes.or(box(10, 0, 0, 16, 16, 16), box(5, 1, 1, 15, 15, 15));
    private static final VoxelShape NORTH = Shapes.or(box(0, 0, 10, 16, 16, 16), box(1, 1, 5, 15, 15, 15));
    private static final VoxelShape SOUTH = Shapes.or(box(0, 0, 0, 16, 16, 6), box(1, 1, 1, 15, 15, 11));

    public AcceleratorLoci(Properties properties) {
        super(properties);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var component = SlateWork.ACCELERATION.get();
        var stored = image.getComponent(component);
        int remaining = stored == null ? 0 : stored;
        long scale = Math.max(1, (long) remaining * remaining / BOOST);
        long cost = Math.min(scale, Long.MAX_VALUE / BASE_COST) * BASE_COST;
        if (env.extractMedia(cost, true) > 0 || env.extractMedia(cost, false) > 0) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughMedia(cost));
            return new ControlFlow.Stop();
        }
        int next = remaining + Math.min(BOOST, Integer.MAX_VALUE - remaining);
        return continueFrom(image.withComponent(component, next), incoming, pos, state, world);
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
