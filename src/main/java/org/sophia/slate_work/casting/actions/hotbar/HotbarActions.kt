package org.sophia.slate_work.casting.actions.hotbar

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import org.sophia.slate_work.HotbarCasting
import org.sophia.slate_work.blocks.entities.HotbarLociEntity
import ram.talia.moreiotas.api.casting.iota.ItemStackIota

object OpGetHotbarItems : ConstMediaAction {
    override val argc = 0

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val items = HotbarCasting.active(env)?.items()
        return listOf(ListIota(items?.let { inventory ->
            (0 until inventory.containerSize).map { ItemStackIota.createFiltered(inventory.getItem(it)) }
        } ?: emptyList()))
    }
}

object OpSetHotbarSlot : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val slot = args.getIntBetween(0, 0, HotbarLociEntity.SLOT_COUNT - 1, argc)
        HotbarCasting.active(env)?.select(slot)
        return emptyList()
    }
}
