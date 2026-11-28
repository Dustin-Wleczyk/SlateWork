package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.ItemStack;
import org.sophia.slate_work.HotbarCasting;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Predicate;

@Mixin(value = CastingEnvironment.class, remap = false)
abstract class HotbarWithdrawalMixin {
    @WrapMethod(method = "withdrawItem")
    private boolean slateWork$withdrawThroughHotbar(Predicate<ItemStack> matches, int count, boolean remove, Operation<Boolean> original) {
        if (count > 0 && (Object) this instanceof CircleCastEnv circle && HotbarCasting.active(circle) != null) {
            return HotbarCasting.withdrawFromVessels(circle, matches, count, remove,
                remaining -> original.call(matches, remaining, remove));
        }
        return original.call(matches, count, remove);
    }
}
