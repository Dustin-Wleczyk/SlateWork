package org.sophia.slate_work

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction
import org.sophia.slate_work.blocks.StorageLocusEntity
import java.math.BigInteger

object SortItems : SpellAction {
    override val argc = 0

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val positions = env.circleState().currentImage.getComponent(SlateWork.LOCI.get()).orEmpty().distinct()
            .filter { env.world.getBlockEntity(it) is StorageLocusEntity }
        if (positions.isEmpty()) throw MissingStorage()

        val spell = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                val vessels = positions.map { env.world.getBlockEntity(it) as? StorageLocusEntity ?: return }
                val totals = linkedMapOf<ItemResource, BigInteger>()
                for (vessel in vessels) {
                    val storage = vessel.storage()
                    for (slot in 0 until storage.size()) {
                        val count = storage.getAmountAsLong(slot)
                        if (count > 0) totals.merge(storage.getResource(slot), BigInteger.valueOf(count), BigInteger::add)
                    }
                }

                val limit = BigInteger.valueOf(Long.MAX_VALUE)
                val contents = buildList {
                    for ((resource, total) in totals) {
                        var remaining = total
                        while (remaining.signum() > 0) {
                            val quantity = remaining.min(limit)
                            add(StorageLocusEntity.Slot(resource, quantity.longValueExact()))
                            remaining -= quantity
                        }
                    }
                }
                check(contents.size <= vessels.sumOf { it.storage().size() })
                Transaction.openRoot().use { transfer ->
                    var offset = 0
                    for (vessel in vessels) {
                        val end = minOf(offset + vessel.storage().size(), contents.size)
                        vessel.replaceContents(contents.subList(offset, end), transfer)
                        offset = end
                    }
                    transfer.commit()
                }
            }
        }
        return SpellAction.Result(spell, 5 * MediaConstants.CRYSTAL_UNIT, emptyList())
    }
}

internal class MissingStorage : Mishap() {
    override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.GRAY)
    override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error("no_storage_loci_ran")
    override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) = stack
}
