package org.sophia.slate_work.casting.actions

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getPattern
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import org.sophia.slate_work.SlateWork
import org.sophia.slate_work.blocks.entities.MacroLociEntity

object OpSetMacro : SpellAction {
    override val argc = 3

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = BlockPos.containing(args.getVec3(0, argc))
        env.assertPosInRangeForEditing(pos)
        val value = args[1]
        val drawing = args.getPattern(2, argc)
        val locus = env.world.getBlockEntity(pos) as? MacroLociEntity
            ?: throw MishapBadBlock(pos, SlateWork.MACRO.get().name)
        MishapOthersName.getTrueNameMishapFromDatum(env.world, value, env.castingEntity as? ServerPlayer)?.let { throw it }
        if (!locus.canBind(value)) throw MishapBadBlock(pos, Component.translatable("slate_work.mishap.macro_focus"))
        val spell = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (env.canEditBlockAt(pos) && env.world.getBlockEntity(pos) === locus) locus.bind(value, drawing)
            }
        }
        return SpellAction.Result(spell, MediaConstants.DUST_UNIT / 100, emptyList())
    }
}
