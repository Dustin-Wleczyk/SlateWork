package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import org.sophia.slate_work.SlateWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CircleExecutionState.class, remap = false)
abstract class CircleSpeedMixin {
    @Shadow public CastingImage currentImage;

    @Inject(method = "getTickSpeed", at = @At("RETURN"), cancellable = true)
    private void slateWork$adjustStepDelay(CallbackInfoReturnable<Integer> callback) {
        var override = currentImage.getComponent(SlateWork.CIRCLE_DELAY.get());
        if (override != null && override != 0) {
            callback.setReturnValue(Math.max(callback.getReturnValue(), override));
            return;
        }
        var remaining = currentImage.getComponent(SlateWork.ACCELERATION.get());
        if (remaining != null && remaining > 0) callback.setReturnValue(Math.max(1, callback.getReturnValue() - remaining));
    }
}
