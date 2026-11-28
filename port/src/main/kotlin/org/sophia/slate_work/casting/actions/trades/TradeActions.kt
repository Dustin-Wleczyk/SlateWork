package org.sophia.slate_work.casting.actions.trades

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getEntity
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.phys.Vec3
import org.sophia.slate_work.SlateWork
import org.sophia.slate_work.blocks.entities.TradeLociEntity
import ram.talia.moreiotas.api.casting.iota.ItemStackIota

private fun CastingEnvironment.merchant(pos: BlockPos): TradeLociEntity =
    world.getBlockEntity(pos) as? TradeLociEntity ?: throw MishapBadBlock(pos, SlateWork.TRADE.get().name)

object OpGetTrades : ConstMediaAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRange(pos)
        return listOf(ListIota(env.merchant(pos).offers.map { offer ->
            ListIota(buildList<Iota> {
                add(ItemStackIota.createFiltered(offer.costA.copy()))
                if (!offer.costB.isEmpty) add(ItemStackIota.createFiltered(offer.costB.copy()))
                add(ItemStackIota.createFiltered(offer.assemble()))
                add(DoubleIota(offer.uses.toDouble() / offer.maxUses.coerceAtLeast(1)))
            })
        }))
    }
}

object OpExchangeMind : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val target = args.getEntity(env.world, 1, argc)
        env.assertEntityInRange(target)
        if (target !is Villager || !target.isAlive || target.isTrading) throw MishapBadEntity.of(target, "villager")
        val merchant = env.merchant(pos)
        return SpellAction.Result(Spell(pos, merchant, target), MediaConstants.CRYSTAL_UNIT,
            listOf(ParticleSpray.burst(target.position(), 1.0)))
    }

    private data class Spell(val pos: BlockPos, val merchant: TradeLociEntity, val target: Villager) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (env.world.getBlockEntity(pos) === merchant && env.canEditBlockAt(pos) && env.isEntityInRange(target)) {
                merchant.exchangeMind(env.world, target)
            }
        }
    }
}

object OpInduceRestock : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val merchant = env.merchant(pos)
        return SpellAction.Result(Spell(pos, merchant), 5 * MediaConstants.CRYSTAL_UNIT,
            listOf(ParticleSpray.burst(Vec3.atCenterOf(pos), 1.0)))
    }

    private data class Spell(val pos: BlockPos, val merchant: TradeLociEntity) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (env.world.getBlockEntity(pos) === merchant && env.canEditBlockAt(pos)) merchant.restock(env.world)
        }
    }
}
