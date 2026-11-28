package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.ICircleComponent;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.sophia.slate_work.SlateWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ICircleComponent.class)
public interface CircleWaveSoundMixin {
    @WrapOperation(method = "sfx", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private static void slateWork$adjustWaveSound(Level level, Entity excluded, double x, double y, double z,
                                                  Holder<SoundEvent> sound, SoundSource source, float volume, float pitch,
                                                  Operation<Void> original, @Local(argsOnly = true) BlockEntityAbstractImpetus impetus) {
        var wave = impetus == null ? null : impetus.getExecutionState();
        var factor = wave == null ? null : wave.currentImage.getComponent(SlateWork.CIRCLE_VOLUME.get());
        if (factor == null) original.call(level, excluded, x, y, z, sound, source, volume, pitch);
        else if (factor > 0) original.call(level, excluded, x, y, z, sound, source, volume * factor.floatValue(), pitch);
    }
}
