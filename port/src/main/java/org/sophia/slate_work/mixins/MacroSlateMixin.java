package org.sophia.slate_work.mixins;

import at.petrak.hexcasting.api.casting.eval.ExecutionClientView;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.common.blocks.circles.BlockSlate;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import org.sophia.slate_work.SlateWork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockSlate.class)
public abstract class MacroSlateMixin {
    @WrapOperation(method = "acceptControlFlow", at = @At(value = "INVOKE",
        target = "Lat/petrak/hexcasting/api/casting/eval/vm/CastingVM;queueExecuteAndWrapIota(Lat/petrak/hexcasting/api/casting/iota/Iota;Lnet/minecraft/server/level/ServerLevel;)Lat/petrak/hexcasting/api/casting/eval/ExecutionClientView;"))
    private ExecutionClientView slateWork$expand(CastingVM vm, Iota drawing, ServerLevel world, Operation<ExecutionClientView> original) {
        var macros = vm.getImage().getComponent(SlateWork.MACROS.get());
        var program = macros == null ? null : macros.get(((PatternIota) drawing).getPattern().getSignature().toAnglesString());
        if (program instanceof ListIota list) return vm.queueExecuteAndWrapIotas(list.getList(), world);
        return original.call(vm, program == null ? drawing : program, world);
    }
}
