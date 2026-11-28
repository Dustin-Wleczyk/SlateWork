package org.sophia.slate_work.casting.actions.storage

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.core.BlockPos
import net.minecraft.world.item.ItemStack
import org.sophia.slate_work.SlateWork
import org.sophia.slate_work.blocks.entities.CraftingLociEntity
import ram.talia.moreiotas.api.casting.iota.ItemStackIota
import ram.talia.moreiotas.api.casting.iota.ItemTypeIota

private fun CastingEnvironment.assembler(pos: BlockPos): CraftingLociEntity =
    world.getBlockEntity(pos) as? CraftingLociEntity ?: throw MishapBadBlock(pos, SlateWork.CRAFTING.get().name)

object OpSetCraftingLoci : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val input = args.getList(1, argc)
        if (input.size > CraftingLociEntity.GRID_SIZE) {
            throw MishapInvalidIota.of(args[1], 0, "crafting_grid_size", CraftingLociEntity.GRID_SIZE)
        }
        val selected = input.map { item ->
            when (item) {
                is NullIota -> ItemStack.EMPTY
                is ItemTypeIota -> item.item.defaultInstance
                is ItemStackIota -> item.itemStack
                else -> throw MishapInvalidIota.ofType(item, 0, "itemtype")
            }
        }
        val assembler = env.assembler(pos)
        val spell = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (env.world.getBlockEntity(pos) === assembler && env.canEditBlockAt(pos)) assembler.selectGrid(selected)
            }
        }
        return SpellAction.Result(spell, MediaConstants.DUST_UNIT / 100, emptyList())
    }
}

object OpGetCraftingCount : ConstMediaAction {
    override val argc = 1
    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRange(pos)
        return listOf(DoubleIota(env.assembler(pos).craftCount.toDouble()))
    }
}

object OpSetCraftingCount : SpellAction {
    override val argc = 2
    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getBlockPos(0, argc)
        env.assertPosInRangeForEditing(pos)
        val count = args.getIntBetween(1, 1, Int.MAX_VALUE, argc)
        val assembler = env.assembler(pos)
        val spell = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (env.world.getBlockEntity(pos) === assembler && env.canEditBlockAt(pos)) assembler.craftCount = count
            }
        }
        return SpellAction.Result(spell, 0L, emptyList())
    }
}
