package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.MacroLociEntity;

import java.util.HashMap;
import java.util.Map;

public final class MacroLoci extends MountedLocus implements EntityBlock {
    public static final BooleanProperty FOCUS = BooleanProperty.create("focus");
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateAll(
        Shapes.or(box(0, 0, 15, 16, 16, 16), box(2, 2, 12, 14, 14, 15)));

    public MacroLoci(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FOCUS, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FOCUS);
    }

    @Override public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
                                                   BlockPos pos, BlockState state, ServerLevel level) {
        if (!(level.getBlockEntity(pos) instanceof MacroLociEntity loci)) return new ControlFlow.Stop();
        var program = loci.contents();
        if (program == null || !(program instanceof ListIota || program.executable())) {
            fakeThrowMishap(pos, state, image, env,
                new MishapBadBlock(pos, Component.translatable("slate_work.mishap.macro_focus")));
            return new ControlFlow.Stop();
        }
        var existing = image.getComponent(SlateWork.MACROS.get());
        Map<String, Iota> macros = existing == null ? new HashMap<>() : new HashMap<>(existing);
        macros.put(loci.getPattern().getSignature().toAnglesString(), program);
        return continueFrom(image.withComponent(SlateWork.MACROS.get(), Map.copyOf(macros)), incoming, pos, state, level);
    }

    @Override protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                                     Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MacroLociEntity loci)) return InteractionResult.PASS;
        if (held.getCapability(HexCapabilities.Item.IOTA) != null) {
            if (!level.isClientSide()) {
                var installed = player.hasInfiniteMaterials() ? held.copyWithCount(1) : held.split(1);
                var removed = loci.exchangeFocus(installed);
                level.setBlock(pos, state.setValue(FOCUS, true), Block.UPDATE_CLIENTS);
                if (!removed.isEmpty() && !player.addItem(removed)) Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), removed);
            }
            return InteractionResult.SUCCESS;
        }
        if (!loci.getFocus().isEmpty()) return takeFocus(state, level, pos, player, loci);
        return InteractionResult.PASS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof MacroLociEntity loci) || loci.getFocus().isEmpty()) {
            return InteractionResult.PASS;
        }
        return takeFocus(state, level, pos, player, loci);
    }

    private static InteractionResult takeFocus(BlockState state, Level level, BlockPos pos, Player player, MacroLociEntity loci) {
        if (!level.isClientSide()) {
            var removed = loci.exchangeFocus(ItemStack.EMPTY);
            level.setBlock(pos, state.setValue(FOCUS, false), Block.UPDATE_CLIENTS);
            if (!player.addItem(removed)) Containers.dropItemStack(level, player.getX(), player.getY(), player.getZ(), removed);
        }
        return InteractionResult.SUCCESS;
    }

    @Override public MacroLociEntity newBlockEntity(BlockPos pos, BlockState state) { return new MacroLociEntity(pos, state); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(BlockStateProperties.FACING));
    }
}
