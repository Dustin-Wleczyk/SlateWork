package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.sophia.slate_work.SlateWork;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CircleCastEnv.class)
public abstract class CircleCastSoundMixin {
    @Shadow @Final protected CircleExecutionState execState;

    @WrapOperation(method = "postExecution", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void slateWork$adjustCastSound(ServerLevel level, Entity excluded, BlockPos pos, SoundEvent sound,
                                           SoundSource source, float volume, float pitch, Operation<Void> original) {
        var factor = execState.currentImage.getComponent(SlateWork.CIRCLE_VOLUME.get());
        if (factor == null) original.call(level, excluded, pos, sound, source, volume, pitch);
        else if (factor > 0) original.call(level, excluded, pos, sound, source, volume * factor.floatValue(), pitch);
    }
}
