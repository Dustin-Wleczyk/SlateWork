package org.sophia.slate_work.item;

import at.petrak.hexcasting.common.lib.HexSounds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.impetus.ListeningImpetusEntity;

import java.util.List;
import java.util.function.Consumer;

public final class WhisperingStone extends Item {
    public record Binding(String string, BlockPos pos, Identifier dimension) {
        public static final Codec<Binding> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("string").forGetter(Binding::string),
            BlockPos.CODEC.fieldOf("pos").forGetter(Binding::pos),
            Identifier.CODEC.fieldOf("dim").forGetter(Binding::dimension)
        ).apply(i, Binding::new));

        public static final StreamCodec<ByteBuf, Binding> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Binding::string, BlockPos.STREAM_CODEC, Binding::pos,
            Identifier.STREAM_CODEC, Binding::dimension, Binding::new);

        public boolean isIn(Level level) { return dimension.equals(level.dimension().identifier()); }
    }

    public WhisperingStone(Properties properties) { super(properties); }

    public static List<ItemStack> equipped(Player player) {
        return List.of(player.getMainHandItem(), player.getOffhandItem(), player.getItemBySlot(EquipmentSlot.CHEST));
    }

    @Override
    public InteractionResult useOn(UseOnContext use) {
        var player = use.getPlayer();
        var level = use.getLevel();
        var stack = use.getItemInHand();
        if (player != null && player.isShiftKeyDown() && stack.has(SlateWork.WHISPER_BINDING.get())) {
            if (!level.isClientSide()) clear(level, player, stack);
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(use.getClickedPos()) instanceof ListeningImpetusEntity listener
            && !listener.moniker().equals(ListeningImpetusEntity.DEFAULT)) {
            if (!level.isClientSide()) {
                stack.set(SlateWork.WHISPER_BINDING.get(), new Binding(listener.moniker(), use.getClickedPos(), level.dimension().identifier()));
                level.playSound(null, use.getClickedPos(), HexSounds.ABACUS.value(), SoundSource.PLAYERS, 1f, 1f);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var binding = stack.get(SlateWork.WHISPER_BINDING.get());
        if (binding == null) return super.use(level, player, hand);

        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) {
                clear(level, player, stack);
            } else if (binding.isIn(level)) {
                var chunk = server.getChunkSource().getChunkNow(binding.pos().getX() >> 4, binding.pos().getZ() >> 4);
                if (chunk != null && chunk.getBlockEntities().get(binding.pos()) instanceof ListeningImpetusEntity listener) {
                    stack.set(SlateWork.WHISPER_BINDING.get(), new Binding(listener.moniker(), binding.pos(), binding.dimension()));
                    level.playSound(null, player.blockPosition(), HexSounds.ABACUS_SHAKE.value(), SoundSource.PLAYERS, 1f, 1f);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void clear(Level level, Player player, ItemStack stack) {
        stack.remove(SlateWork.WHISPER_BINDING.get());
        level.playSound(null, player.blockPosition(), HexSounds.ABACUS_SHAKE.value(), SoundSource.PLAYERS, 1f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flags) {
        var binding = stack.get(SlateWork.WHISPER_BINDING.get());
        if (binding == null) {
            tooltip.accept(Component.translatable("item.slate_work.whispering_stone.no_cords").withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.accept(Component.translatable("item.slate_work.whispering_stone.string")
            .append(Component.literal(binding.string()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
        tooltip.accept(Component.translatable("item.slate_work.whispering_stone.cords")
            .append(Component.literal("(" + binding.pos().toShortString() + ")").withStyle(ChatFormatting.RED)));
    }
}
