package org.sophia.slate_work.casting.actions

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.world.phys.Vec3
import org.sophia.slate_work.mixins.CircleExecutionAccess

class CircleReflection(private val reflect: (CircleCastEnv) -> Iota) : ConstMediaAction {
    override val argc = 0

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        if (env !is CircleCastEnv) throw MishapNoSpellCircle()
        return listOf(reflect(env))
    }

    companion object {
        @JvmField
        val POSITION = CircleReflection { env ->
            Vec3Iota(Vec3.atCenterOf(env.circleState().currentPos))
        }

        @JvmField
        val NORMAL = CircleReflection { env ->
            val pos = env.circleState().currentPos
            val state = env.world.getBlockState(pos)
            val component = state.block as? BlockCircleComponent
            val normal = component?.normalDir(pos, state, env.world)
            Vec3Iota(normal?.let { Vec3.atLowerCornerOf(it.unitVec3i) } ?: Vec3.ZERO)
        }

        @JvmField
        val SPEED = CircleReflection { env ->
            DoubleIota((env.circleState() as CircleExecutionAccess).slateWorkTickSpeed().toDouble())
        }

        @JvmField
        val MEDIA = CircleReflection { env ->
            val impetus = env.impetus ?: throw MishapNoSpellCircle()
            DoubleIota(impetus.media.toDouble() / MediaConstants.DUST_UNIT)
        }
    }
}
