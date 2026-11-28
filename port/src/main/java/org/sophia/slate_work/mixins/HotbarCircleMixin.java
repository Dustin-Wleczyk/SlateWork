package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment.HeldItemInfo;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment.StackDiscoveryMode;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.sophia.slate_work.HotbarCasting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

@Mixin(value = CircleCastEnv.class, remap = false)
abstract class HotbarCircleMixin {
    @Inject(method = "getUsableStacks", at = @At("RETURN"), cancellable = true)
    private void slateWork$addHotbarStacks(StackDiscoveryMode mode, CallbackInfoReturnable<List<ItemStack>> callback) {
        var hotbar = HotbarCasting.active((CircleCastEnv) (Object) this);
        if (hotbar == null) return;
        var available = hotbar.orderedStacks();
        available.addAll(callback.getReturnValue());
        callback.setReturnValue(available);
    }

    @Inject(method = "getPrimaryStacks", at = @At("RETURN"), cancellable = true)
    private void slateWork$addSelectedSlot(CallbackInfoReturnable<List<HeldItemInfo>> callback) {
        var hotbar = HotbarCasting.active((CircleCastEnv) (Object) this);
        if (hotbar == null) return;
        var stacks = new ArrayList<HeldItemInfo>(callback.getReturnValue().size() + 1);
        stacks.add(new HeldItemInfo(hotbar.selectedStack(), InteractionHand.OFF_HAND));
        stacks.addAll(callback.getReturnValue());
        callback.setReturnValue(stacks);
    }

    @Inject(method = "replaceItem", at = @At("HEAD"), cancellable = true)
    private void slateWork$replaceSelected(Predicate<ItemStack> matches, ItemStack replacement, @Nullable InteractionHand hand,
                                          CallbackInfoReturnable<Boolean> callback) {
        if (hand == InteractionHand.MAIN_HAND) return;
        var hotbar = HotbarCasting.active((CircleCastEnv) (Object) this);
        if (hotbar != null && hotbar.replace(matches, replacement)) callback.setReturnValue(true);
    }
}
