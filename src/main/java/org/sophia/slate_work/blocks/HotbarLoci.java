package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.GUI.HotbarLociMenu;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public final class HotbarLoci extends MountedLocus implements EntityBlock {
    private static final VoxelShape FLOOR = Shapes.or(BlockSlate.AABB_FLOOR, box(1, 1, 1, 15, 4, 15));
    private static final VoxelShape CEILING = Shapes.or(BlockSlate.AABB_CEILING, box(1, 12, 1, 15, 15, 15));
    private static final VoxelShape EAST_WALL = Shapes.or(BlockSlate.AABB_EAST_WALL, box(1, 1, 1, 4, 15, 15));
    private static final VoxelShape WEST_WALL = Shapes.or(BlockSlate.AABB_WEST_WALL, box(12, 1, 1, 15, 15, 15));
    private static final VoxelShape NORTH_WALL = Shapes.or(BlockSlate.AABB_NORTH_WALL, box(1, 1, 12, 15, 15, 15));
    private static final VoxelShape SOUTH_WALL = Shapes.or(BlockSlate.AABB_SOUTH_WALL, box(1, 1, 1, 15, 15, 4));

    public HotbarLoci(Properties properties) { super(properties); }

    @Override public HotbarLociEntity newBlockEntity(BlockPos pos, BlockState state) { return new HotbarLociEntity(pos, state); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR;
            case DOWN -> CEILING;
            case EAST -> EAST_WALL;
            case WEST -> WEST_WALL;
            case NORTH -> NORTH_WALL;
            case SOUTH -> SOUTH_WALL;
        };
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HotbarLociEntity hotbar)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new HotbarLociMenu(id, inventory, hotbar), Component.translatable(getDescriptionId())));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                                    BlockState state, ServerLevel world) {
        if (!(world.getBlockEntity(pos) instanceof HotbarLociEntity)) return new ControlFlow.Stop();
        return continueFrom(image.withComponent(SlateWork.HOTBAR_BINDING.get(), pos.immutable()), incoming, pos, state, world);
    }
}
