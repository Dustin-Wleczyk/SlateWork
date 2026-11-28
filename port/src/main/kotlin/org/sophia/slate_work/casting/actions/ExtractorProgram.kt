package org.sophia.slate_work.casting.actions

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.mod.HexTags
import at.petrak.hexcasting.forge.casting.SpellPermissions
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.Transaction
import org.sophia.slate_work.SlateWork
import org.sophia.slate_work.blocks.BlockBreakLoci
import org.sophia.slate_work.blocks.BlockBreakLociEntity
import org.sophia.slate_work.blocks.StorageLocusEntity
import ram.talia.moreiotas.api.casting.iota.ItemTypeIota

object ExtractorProgram {
    fun run(locus: BlockBreakLoci, env: CircleCastEnv, image: CastingImage, filter: ListIota,
            extractor: BlockBreakLociEntity, state: BlockState): CastingImage? {
        val world = env.world
        val pos = extractor.blockPos
        val facing = state.getValue(BlockStateProperties.FACING)
        val bounds = env.circleState().bounds
        val distance = when (facing) {
            Direction.NORTH -> pos.z - bounds.min().z
            Direction.SOUTH -> bounds.max().z - pos.z
            Direction.EAST -> bounds.max().x - pos.x
            Direction.WEST -> pos.x - bounds.min().x
            Direction.DOWN -> pos.y - bounds.min().y
            Direction.UP -> bounds.max().y - pos.y
        }
        val rack = extractor.enchantments()
        val registries = world.registryAccess()
        val fortune = rack.getLevel(registries.getOrThrow(Enchantments.FORTUNE))
        val efficiency = rack.getLevel(registries.getOrThrow(Enchantments.EFFICIENCY))
        val silk = rack.getLevel(registries.getOrThrow(Enchantments.SILK_TOUCH))
        val pickaxe = ItemStack(Items.NETHERITE_PICKAXE).apply { set(DataComponents.ENCHANTMENTS, rack) }
        val base = image.stack.dropRight(1)
        var current = image

        for (step in 1..distance) {
            val target = pos.relative(facing, step)
            if (!world.hasChunkAt(target) || !env.isVecInAmbit(Vec3.atCenterOf(target))) continue
            val observed = world.getBlockState(target)
            val predicateInput = base.appended(Vec3Iota(Vec3.atCenterOf(target))).appended(ItemTypeIota(observed.block))
            val vm = CastingVM(current.copy(stack = predicateInput).withUsedOp(), env)
            val result = vm.queueExecuteAndWrapIotas(filter.list, world)
            if (!result.resolutionType.success) return null
            current = vm.image
            val answer = if (current.stack.isEmpty()) NullIota() else current.stack.last()
            if (answer !is BooleanIota) {
                locus.fakeThrowMishap(pos, state, current, env, MishapInvalidIota.ofType(answer, 0, "boolean"))
                return null
            }
            if (!answer.bool || observed.isAir || observed.getDestroySpeed(world, target) < 0
                || world.getBlockState(target) != observed || !env.hasEditPermissionsAtEnvironment(target)
                || !SpellPermissions.isBreakingAllowed(world, target, observed, env.castingEntity as? ServerPlayer)
                || world.getBlockState(target) != observed) continue

            val starting = if (observed.`is`(HexTags.Blocks.CHEAP_TO_BREAK_BLOCK)) MediaConstants.DUST_UNIT / 100 else MediaConstants.DUST_UNIT / 8
            val beforeEfficiency = starting + fortune * MediaConstants.DUST_UNIT + if (silk > 0) MediaConstants.SHARD_UNIT else 0
            val cost = if (efficiency > 0) (beforeEfficiency / (1.5 * efficiency)).toLong().coerceAtLeast(1) else beforeEfficiency
            if (env.extractMedia(cost, true) != 0L) {
                locus.fakeThrowMishap(pos, state, current, env, MishapNotEnoughMedia(cost))
                return null
            }

            env.extractMedia(cost, false)

            val entity = world.getBlockEntity(target)
            val drops = Block.getDrops(observed, world, target, entity, env.castingEntity, pickaxe)
            if (world.destroyBlock(target, false, env.castingEntity)) {
                for (drop in drops) storeOrDrop(env, current, target, drop)
            }
        }
        return current.copy(stack = image.stack)
    }

    private fun storeOrDrop(env: CircleCastEnv, image: CastingImage, pos: BlockPos, drop: ItemStack) {
        val world = env.world
        val resource = ItemResource.of(drop)
        var remaining = drop.count
        Transaction.openRoot().use { tx ->
            for (vessel in image.getComponent(SlateWork.LOCI.get()).orEmpty().distinct()) {
                if (remaining == 0) break
                val storage = (world.getBlockEntity(vessel) as? StorageLocusEntity)?.storage() ?: continue
                remaining -= storage.insert(resource, remaining, tx)
            }
            tx.commit()
        }
        if (remaining > 0) Block.popResource(world, pos, drop.copyWithCount(remaining))
    }
}
