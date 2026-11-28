package org.sophia.slate_work.blocks.impetus;

import at.petrak.hexcasting.api.block.circle.BlockAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.common.lib.HexSounds;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.sophia.slate_work.SlateWork;
import ram.talia.moreiotas.api.casting.iota.StringIota;

public final class ListeningImpetus extends BlockAbstractImpetus {
    public ListeningImpetus(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends BlockEntityAbstractImpetus> getBlockEntityType() {
        return SlateWork.LISTENING_ENTITY.get();
    }

    @Override
    public ListeningImpetusEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ListeningImpetusEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ListeningImpetusEntity listener)) {
            return InteractionResult.PASS;
        }
        var holder = stack.getCapability(HexCapabilities.Item.IOTA);
        if (holder != null && holder.readIota() instanceof StringIota text && !text.getString().isBlank()) {
            if (level instanceof ServerLevel server) {
                if (!server.mayInteract(player, pos)) return InteractionResult.FAIL;
                listener.bind(text.getString());
                server.playSound(null, pos, HexSounds.IMPETUS_REDSTONE_DING.value(), SoundSource.BLOCKS, 1f, 1f);
            }
            return InteractionResult.SUCCESS;
        }
        if (listener.canPlaceItem(0, stack)) {
            if (level instanceof ServerLevel server) {
                if (!server.mayInteract(player, pos)) return InteractionResult.FAIL;
                listener.insertMedia(stack);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.isShiftKeyDown()
            || !(level.getBlockEntity(pos) instanceof ListeningImpetusEntity listener)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (!server.mayInteract(player, pos)) return InteractionResult.FAIL;
            listener.bind(ListeningImpetusEntity.DEFAULT);
            server.playSound(null, pos, HexSounds.IMPETUS_REDSTONE_CLEAR.value(), SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }
}
