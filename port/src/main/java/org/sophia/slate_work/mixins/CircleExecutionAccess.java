package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = CircleExecutionState.class, remap = false)
public interface CircleExecutionAccess {
    @Invoker("getTickSpeed") int slateWorkTickSpeed();
}
