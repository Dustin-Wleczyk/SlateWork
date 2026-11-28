package org.sophia.slate_work.casting.actions.sentinel

import at.petrak.hexcasting.api.casting.asActionResult
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import net.minecraft.network.chat.Component
import org.sophia.slate_work.SlateWork
import org.sophia.slate_work.blocks.SentinelLoci

object OpGetSents : ConstMediaAction {
    override val argc = 0

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        return SentinelLoci.active(env, env.circleState().currentImage)
            .map { Vec3Iota(it.sentPos) }.asActionResult
    }
}

object OpSetSents : Action {
    override fun operate(env: CastingEnvironment, image: CastingImage, continuation: SpellContinuation): OperationResult {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val stack = image.stack
        val input = stack.getList(stack.lastIndex, 1)
        val caches = SentinelLoci.active(env, image)
        if (caches.isEmpty()) throw MishapBadBlock(env.circleState().currentPos, SlateWork.SENTINEL.get().name)
        if (input.size > caches.size) {
            throw MishapInvalidIota(stack.last(), 0, Component.translatable("slate_work.mishap.sentinel_list_length", caches.size))
        }
        val targets = input.indices.map { index ->
            input.getVec3(index).also {
                env.assertVecInWorld(it)
                env.assertVecInRange(it)
            }
        }

        val type = SlateWork.SENTINEL_COUNT.get()
        val previous = (image.getComponent(type) ?: 0L).coerceAtLeast(0L)
        val moved = targets.indices.count { index -> caches[index].sentPos != targets[index] }
        val cost = try {
            Math.addExact(MediaConstants.DUST_UNIT, Math.multiplyExact(MediaConstants.DUST_UNIT / 8, previous))
        } catch (_: ArithmeticException) {
            throw MishapNotEnoughMedia(Long.MAX_VALUE)
        }
        if (env.extractMedia(cost, true) > 0 || env.extractMedia(cost, false) > 0) throw MishapNotEnoughMedia(cost)
        targets.forEachIndexed { index, target -> caches[index].moveTo(target) }

        val next = image.copy(stack = stack.init()).withComponent(type, previous + moved)
        return OperationResult(next, emptyList(), continuation, HexEvalSounds.NORMAL_EXECUTE.get())
    }
}
