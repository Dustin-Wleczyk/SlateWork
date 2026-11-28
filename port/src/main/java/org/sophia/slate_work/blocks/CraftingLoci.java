package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.common.lib.HexSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.sophia.slate_work.GUI.Ghost3x3ScreenHandler;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.MissingStorage;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.CraftingLociEntity;

import java.util.EnumSet;

public final class CraftingLoci extends BlockCircleComponent implements EntityBlock {
    private static final VoxelShape OUTLINE = Shapes.or(
        box(0, 0, 0, 16, 2, 2), box(0, 0, 0, 2, 2, 16),
        box(14, 0, 0, 16, 2, 16), box(0, 0, 14, 16, 2, 16),
        box(7, 0, 0, 9, 14, 2), box(7, 0, 14, 9, 14, 16),
        box(0, 0, 7, 2, 14, 9), box(14, 0, 7, 16, 14, 9),
        box(5, 4, 5, 11, 10, 11), box(0, 6, 7, 16, 8, 9),
        box(7, 6, 0, 9, 8, 16), box(0, 12, 0, 16, 14, 16));

    public CraftingLoci(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CraftingLociEntity assembler)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new Ghost3x3ScreenHandler(id, inventory, assembler),
                Component.translatable(getDescriptionId())));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public CraftingLociEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraftingLociEntity(pos, state);
    }
    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int depth) { return Direction.UP; }
    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) { return 0.5F; }
    @Override public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel world) {
        return incoming != Direction.UP;
    }

    @Override
    public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        var exits = EnumSet.allOf(Direction.class);
        exits.remove(Direction.UP);
        return exits;
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        if (!(world.getBlockEntity(pos) instanceof CraftingLociEntity assembler)) return new ControlFlow.Stop();
        var positions = image.getComponent(SlateWork.LOCI.get());
        var vessels = positions == null ? java.util.List.<StorageLocusEntity>of() : positions.stream().distinct()
            .map(world::getBlockEntity).filter(StorageLocusEntity.class::isInstance)
            .map(StorageLocusEntity.class::cast).toList();
        if (vessels.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MissingStorage());
            return new ControlFlow.Stop();
        }

        var crafted = assembler.craft(world, vessels.stream().map(StorageLocusEntity::storage).toList());
        if (crafted) world.playSound(null, pos, HexSounds.IMPETUS_REDSTONE_DING.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(
            image.copy(image.getStack().appended(new BooleanIota(crafted)), image.getParenCount(), image.getParenthesized(),
                image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents()),
            exits.stream().map(direction -> exitPositionFromDirection(pos, direction)).toList());
    }
}
