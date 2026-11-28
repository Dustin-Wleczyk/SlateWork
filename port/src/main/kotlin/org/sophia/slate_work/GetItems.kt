package org.sophia.slate_work

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.eval.CastResult
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame
import at.petrak.hexcasting.api.casting.eval.vm.FrameEvaluate
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getBool
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.getPositiveInt
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.transfer.transaction.Transaction
import org.sophia.slate_work.blocks.StorageLocusEntity
import java.util.Optional

object GetItems : Action {
    override fun operate(env: CastingEnvironment, image: CastingImage, continuation: SpellContinuation): OperationResult {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val code = image.stack.getList(image.stack.lastIndex, image.stack.size)
        val base = image.stack.init()
        val vessels = env.circleState().currentImage.getComponent(SlateWork.LOCI.get()).orEmpty()
            .mapNotNull { env.world.getBlockEntity(it) as? StorageLocusEntity }
        val cost = vessels.size * (MediaConstants.DUST_UNIT / 4)
        if (env.extractMedia(cost, true) > 0) throw MishapNotEnoughMedia(cost)

        val candidates = buildList {
            for (vessel in vessels) {
                val storage = vessel.storage()
                for (slot in 0 until storage.size()) {
                    val count = storage.getAmountAsLong(slot)
                    if (count > 0) add(RetrievalCandidate(vessel.blockPos, StoredStack(storage.getResource(slot), count)))
                }
            }
        }
        return OperationResult(image.withUsedOp().copy(stack = base),
            listOf(OperatorSideEffect.ConsumeMedia(cost)),
            continuation.pushFrame(GetItemsFrame(code, base, candidates, Optional.empty())),
            HexEvalSounds.SPELL.get())
    }
}

internal data class RetrievalCandidate(val position: BlockPos, val stack: StoredStack) {
    companion object {
        val CODEC: Codec<RetrievalCandidate> = RecordCodecBuilder.create { builder ->
            builder.group(BlockPos.CODEC.fieldOf("position").forGetter(RetrievalCandidate::position),
                StoredStack.CODEC.fieldOf("stack").forGetter(RetrievalCandidate::stack))
                .apply(builder, ::RetrievalCandidate)
        }
    }
}

@ConsistentCopyVisibility
data class GetItemsFrame internal constructor(
    private val code: TreeList<Iota>,
    private val base: TreeList<Iota>,
    private val remaining: List<RetrievalCandidate>,
    private val previous: Optional<RetrievalCandidate>,
) : ContinuationFrame {
    override val type get() = TYPE
    override fun size() = code.size + base.size + remaining.size + if (previous.isPresent) 1 else 0
    override fun breakDownwards(stack: TreeList<Iota>) = true to stack

    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        val image = harness.image.withUsedOp()
        val effects = try {
            if (harness.env !is CircleCastEnv) throw MishapNoSpellCircle()
            previous.map { result(it, image.stack, harness.env) }.orElse(emptyList())
        } catch (mishap: Mishap) {
            val context = Mishap.Context(null, Component.translatable("hexcasting.action.slate_work:get_item"))
            return CastResult(ListIota(code), continuation, image,
                listOf(OperatorSideEffect.DoMishap(mishap, context)), ResolvedPatternType.ERRORED,
                HexEvalSounds.NORMAL_EXECUTE.get())
        }

        val candidate = remaining.firstOrNull()
        if (candidate == null) {
            return CastResult(ListIota(code), continuation, image.copy(stack = base), effects,
                ResolvedPatternType.EVALUATED, HexEvalSounds.NORMAL_EXECUTE.get())
        }
        val next = continuation.pushFrame(copy(remaining = remaining.drop(1), previous = Optional.of(candidate)))
            .pushFrame(FrameEvaluate(code, true))
        return CastResult(ListIota(code), next, image.copy(stack = base.appended(candidate.stack.toIota())),
            effects, ResolvedPatternType.EVALUATED, HexEvalSounds.NORMAL_EXECUTE.get())
    }

    private fun result(candidate: RetrievalCandidate, stack: TreeList<Iota>, env: CastingEnvironment): List<OperatorSideEffect> {
        val returned = stack.reversedVec()
        if (returned.isEmpty()) throw MishapNotEnoughArgs(1, 0)
        if (!returned.getBool(0)) return emptyList()
        if (returned.size < 3) throw MishapNotEnoughArgs(3, returned.size)

        val output = returned.getVec3(1, 3)
        val amount = returned.getPositiveInt(2, 3)
        env.assertVecInRange(output)
        if (amount == 0) return emptyList()
        return listOf(OperatorSideEffect.AttemptSpell(RetrieveItems(candidate, output, amount)))
    }

    companion object {
        @JvmField
        val TYPE: ContinuationFrame.Type<GetItemsFrame> = object : ContinuationFrame.Type<GetItemsFrame> {
            private val data = RecordCodecBuilder.mapCodec<GetItemsFrame> { builder ->
                builder.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("code").forGetter(GetItemsFrame::code),
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("baseStack").forGetter(GetItemsFrame::base),
                    RetrievalCandidate.CODEC.listOf().fieldOf("toCheck").forGetter(GetItemsFrame::remaining),
                    RetrievalCandidate.CODEC.optionalFieldOf("oldReturn").forGetter(GetItemsFrame::previous)
                ).apply(builder, ::GetItemsFrame)
            }

            override fun codec() = data
            override fun streamCodec() = ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}

private data class RetrieveItems(val candidate: RetrievalCandidate, val output: Vec3, val amount: Int) : RenderedSpell {
    override fun cast(env: CastingEnvironment) {
        if (!env.isVecInAmbit(output)) return
        val world = env.world
        val storage = (world.getBlockEntity(candidate.position) as? StorageLocusEntity)?.storage() ?: return
        val resource = candidate.stack.resource
        val spawned = mutableListOf<ItemEntity>()
        var committed = false
        try {
            Transaction.openRoot().use { transfer ->
                var count = storage.extract(resource, amount, transfer)
                if (count == 0) return
                while (count > 0) {
                    val quantity = minOf(count, resource.maxStackSize)
                    val entity = ItemEntity(world, output.x, output.y, output.z, resource.toStack(quantity), 0.0, 0.0, 0.0)
                    if (!world.addFreshEntity(entity)) return
                    spawned.add(entity)
                    count -= quantity
                }
                transfer.commit()
            }
            committed = true
        } finally {
            if (!committed) spawned.forEach(ItemEntity::discard)
        }
    }
}
