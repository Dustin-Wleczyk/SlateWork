package org.sophia.slate_work.blocks.impetus;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.common.lib.HexSounds;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.item.WhisperingStone;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.ServerChatEvent;

public final class ListeningChat {
    private ListeningChat() {}

    public static void onChat(ServerChatEvent event) {
        var sender = event.getPlayer();
        var text = event.getRawText();
        if (routeWhisper(sender, text)) {
            event.setCanceled(true);
            return;
        }
        var chunks = sender.level().getChunkSource();
        var center = sender.blockPosition();
        int radius = ListeningImpetusEntity.RADIUS;
        double nearestDistance = radius * radius;
        ListeningImpetusEntity nearest = null;
        for (int x = SectionPos.blockToSectionCoord(center.getX() - radius);
             x <= SectionPos.blockToSectionCoord(center.getX() + radius); x++) {
            for (int z = SectionPos.blockToSectionCoord(center.getZ() - radius);
                 z <= SectionPos.blockToSectionCoord(center.getZ() + radius); z++) {
                var chunk = chunks.getChunkNow(x, z);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof ListeningImpetusEntity listener) || listener.isRemoved()
                        || !text.startsWith(listener.moniker())) continue;
                    double distance = Vec3.atCenterOf(listener.getBlockPos()).distanceToSqr(sender.position());
                    if ((distance < nearestDistance || (nearest != null && distance == nearestDistance
                        && listener.getBlockPos().compareTo(nearest.getBlockPos()) < 0)) && listener.getExecutionState() == null) {
                        nearest = listener;
                        nearestDistance = distance;
                    }
                }
            }
        }
        if (nearest != null && nearest.hear(sender, text, false)) {
            event.setCanceled(true);
            sender.level().playSound(null, sender.blockPosition(), HexSounds.READ_LORE_FRAGMENT.value(),
                SoundSource.PLAYERS, 1f, 2f);
        }
    }

    private static boolean routeWhisper(ServerPlayer sender, String text) {
        var level = sender.level();
        for (var stone : WhisperingStone.equipped(sender)) {
            var binding = stone.get(SlateWork.WHISPER_BINDING.get());
            if (binding == null || !(stone.getItem() instanceof WhisperingStone)) continue;

            var chunk = binding.isIn(level)
                ? level.getChunkSource().getChunkNow(binding.pos().getX() >> 4, binding.pos().getZ() >> 4)
                : null;
            if (chunk == null) {
                if (!text.startsWith(binding.string())) continue;
                level.playSound(null, sender.blockPosition(), HexSounds.SCROLL_SCRIBBLE.value(), SoundSource.PLAYERS, 1f, 1f);
                return true;
            }
            if (!(chunk.getBlockEntities().get(binding.pos()) instanceof ListeningImpetusEntity listener) || listener.isRemoved()) {
                if (!text.startsWith(binding.string())) continue;
                stone.remove(SlateWork.WHISPER_BINDING.get());
                level.playSound(null, sender.blockPosition(), HexSounds.CAST_FAILURE.value(), SoundSource.PLAYERS, 1f, 1f);
                return true;
            }
            if (!text.startsWith(listener.moniker())) continue;
            if (listener.getExecutionState() != null) {
                level.playSound(null, sender.blockPosition(), HexSounds.FLIGHT_FINISH.value(), SoundSource.PLAYERS, 1f, 1.5f);
                return true;
            }
            if (listener.hear(sender, text, stone.is(SlateWork.HEXTENDED.get()))) {
                level.playSound(null, sender.blockPosition(), HexSounds.READ_LORE_FRAGMENT.value(), SoundSource.PLAYERS, 1f, 2f);
                return true;
            }
        }
        return false;
    }

    public record Ambit(CircleCastEnv circle) implements CastingEnvironmentComponent.IsVecInRange {
        private static final Key<Ambit> KEY = new Key<>() {};

        @Override public Key<Ambit> getKey() { return KEY; }

        @Override
        public boolean onIsVecInRange(Vec3 vec, boolean current) {
            int radius = ListeningImpetusEntity.RADIUS;
            var state = circle.circleState();
            if (current || Vec3.atCenterOf(state.impetusPos).distanceToSqr(vec) <= radius * radius) return true;
            if (!Boolean.TRUE.equals(state.currentImage.getComponent(SlateWork.WHISPER_EXTENDED.get()))) return false;
            var speakerId = state.currentImage.getComponent(SlateWork.LISTENING_SPEAKER.get());
            var speaker = speakerId == null ? null : circle.getWorld().getPlayerByUUID(speakerId);
            if (speaker == null || vec.distanceToSqr(speaker.position()) > speaker.getBbHeight() * speaker.getBbHeight()) return false;
            return WhisperingStone.equipped(speaker).stream().filter(stack -> stack.is(SlateWork.HEXTENDED.get()))
                .map(stack -> stack.get(SlateWork.WHISPER_BINDING.get()))
                .anyMatch(binding -> binding != null && binding.isIn(circle.getWorld()) && binding.pos().equals(state.impetusPos));
        }
    }
}
