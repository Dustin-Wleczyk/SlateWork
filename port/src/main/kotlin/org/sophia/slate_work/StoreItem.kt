package org.sophia.slate_work

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getItemEntity
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction
import org.sophia.slate_work.blocks.StorageLocusEntity

object StoreItem : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val positions = env.circleState().currentImage.getComponent(SlateWork.LOCI.get()).orEmpty()
            .filter { env.world.getBlockEntity(it) is StorageLocusEntity }
        if (positions.isEmpty()) throw MissingStorage()
        val item = args.getItemEntity(env.world, 0, argc)
        env.assertEntityInRange(item)

        val spell = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (!item.isAlive || item.level() !== env.world || item.item.isEmpty) return
                val storage = positions.mapNotNull { env.world.getBlockEntity(it) as? StorageLocusEntity }
                    .map { it.storage() }
                val resource = ItemResource.of(item.item)
                val count = item.item.count
                val target = storage.lastOrNull { handler ->
                    (0 until handler.size()).any { handler.getResource(it) == resource }
                } ?: storage.firstOrNull { handler ->
                    (0 until handler.size()).any { handler.getResource(it).isEmpty }
                }

                if (target != null) {
                    Transaction.openRoot().use { transfer ->
                        if (target.insert(resource, count, transfer) == count) {
                            transfer.commit()
                            item.discard()
                        }
                    }
                }
            }
        }
        return SpellAction.Result(spell, positions.size * (MediaConstants.DUST_UNIT / 8),
            listOf(ParticleSpray.burst(item.position(), 1.0)))
    }
}
