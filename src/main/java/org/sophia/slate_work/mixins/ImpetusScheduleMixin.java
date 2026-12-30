package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import org.sophia.slate_work.SlateWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = BlockEntityAbstractImpetus.class, remap = false)
abstract class ImpetusScheduleMixin {
    @Redirect(method = "tickExecution", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/api/casting/circles/CircleExecutionState;getTickSpeed()I"))
    private int slateWork$scheduleNextStep(CircleExecutionState state) {
        int delay = ((CircleExecutionAccess) state).slateWorkTickSpeed();
        var override = state.currentImage.getComponent(SlateWork.CIRCLE_DELAY.get());
        if (override != null && override != 0) return delay;
        var component = SlateWork.ACCELERATION.get();
        var remaining = state.currentImage.getComponent(component);
        if (remaining != null && remaining > 0) {
            state.currentImage = state.currentImage.withComponent(component, remaining - 1);
        }
        return delay;
    }
}
