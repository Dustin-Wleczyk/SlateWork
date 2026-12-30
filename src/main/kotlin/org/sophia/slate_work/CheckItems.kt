package org.sophia.slate_work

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
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.transfer.item.ItemResource
import org.sophia.slate_work.blocks.StorageLocusEntity
import ram.talia.moreiotas.api.casting.iota.ItemStackIota

object CheckItems : Action {
    override fun operate(env: CastingEnvironment, image: CastingImage, continuation: SpellContinuation): OperationResult {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        val predicate = image.stack.getList(image.stack.lastIndex, image.stack.size)
        val base = image.stack.init()
        val candidates = buildList {
            for (pos in env.circleState().currentImage.getComponent(SlateWork.LOCI.get()).orEmpty()) {
                val storage = (env.world.getBlockEntity(pos) as? StorageLocusEntity)?.storage() ?: continue
                for (slot in 0 until storage.size()) {
                    val count = storage.getAmountAsLong(slot)
                    if (count > 0) add(StoredStack(storage.getResource(slot), count))
                }
            }
        }
        return if (candidates.isEmpty()) {
            OperationResult(image.withUsedOp().copy(stack = base.appended(BooleanIota(false))),
                emptyList(), continuation, HexEvalSounds.SPELL.get())
        } else {
            OperationResult(image.withUsedOp().copy(stack = base), emptyList(),
                continuation.pushFrame(CheckItemsFrame(predicate, base, candidates, false)), HexEvalSounds.SPELL.get())
        }
    }
}

internal data class StoredStack(val resource: ItemResource, val count: Long) {
    fun toIota() = ItemStackIota.createFiltered(resource.toStack(count.coerceIn(1, Int.MAX_VALUE.toLong()).toInt()))

    companion object {
        val CODEC: Codec<StoredStack> = RecordCodecBuilder.create { builder ->
            builder.group(ItemResource.CODEC.fieldOf("resource").forGetter(StoredStack::resource),
                Codec.LONG.fieldOf("count").forGetter(StoredStack::count)).apply(builder, ::StoredStack)
        }
    }
}

@ConsistentCopyVisibility
data class CheckItemsFrame internal constructor(
    private val predicate: TreeList<Iota>,
    private val base: TreeList<Iota>,
    private val remaining: List<StoredStack>,
    private val readResult: Boolean
) : ContinuationFrame {
    override val type get() = TYPE
    override fun size() = predicate.size + base.size + remaining.size
    override fun breakDownwards(stack: TreeList<Iota>) = true to stack

    override fun evaluate(continuation: SpellContinuation, level: ServerLevel, harness: CastingVM): CastResult {
        val image = harness.image.withUsedOp()
        val found = try {
            if (harness.env !is CircleCastEnv) throw MishapNoSpellCircle()
            if (readResult && image.stack.isEmpty()) throw MishapNotEnoughArgs(1, 0)
            readResult && image.stack.reversedVec().getBool(0)
        } catch (mishap: Mishap) {
            val context = Mishap.Context(null, Component.translatable("hexcasting.action.slate_work:check_item"))
            return CastResult(ListIota(predicate), continuation, image,
                listOf(OperatorSideEffect.DoMishap(mishap, context)), ResolvedPatternType.ERRORED,
                HexEvalSounds.NORMAL_EXECUTE.get())
        }

        val candidate = remaining.firstOrNull()
        if (found || candidate == null) {
            return CastResult(ListIota(predicate), continuation, image.copy(stack = base.appended(BooleanIota(found))),
                emptyList(), ResolvedPatternType.EVALUATED, HexEvalSounds.NORMAL_EXECUTE.get())
        }

        val next = continuation.pushFrame(copy(remaining = remaining.drop(1), readResult = true))
            .pushFrame(FrameEvaluate(predicate, true))
        return CastResult(ListIota(predicate), next, image.copy(stack = image.stack.appended(candidate.toIota())),
            emptyList(), ResolvedPatternType.EVALUATED, HexEvalSounds.NORMAL_EXECUTE.get())
    }

    companion object {
        @JvmField
        val TYPE: ContinuationFrame.Type<CheckItemsFrame> = object : ContinuationFrame.Type<CheckItemsFrame> {
            private val data = RecordCodecBuilder.mapCodec<CheckItemsFrame> { builder ->
                builder.group(
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("predicate").forGetter(CheckItemsFrame::predicate),
                    TreeList.codecOf(IotaType.TYPED_CODEC).fieldOf("base").forGetter(CheckItemsFrame::base),
                    StoredStack.CODEC.listOf().fieldOf("remaining").forGetter(CheckItemsFrame::remaining),
                    Codec.BOOL.fieldOf("read_result").forGetter(CheckItemsFrame::readResult)
                ).apply(builder, ::CheckItemsFrame)
            }

            override fun codec() = data
            override fun streamCodec() = ByteBufCodecs.fromCodecWithRegistries(data.codec())
        }
    }
}
