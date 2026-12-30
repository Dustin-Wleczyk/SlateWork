package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.circles.ICircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.blocks.akashic.AkashicFloodfiller;
import at.petrak.hexcasting.common.blocks.akashic.BlockAkashicRecord;
import at.petrak.hexcasting.common.blocks.akashic.BlockEntityAkashicBookshelf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

public final class AkashicRecordLoci {
    private AkashicRecordLoci() {}

    public static ICircleComponent.ControlFlow accept(CastingImage image, CircleCastEnv env, Direction incoming,
            BlockPos pos, BlockState state, ServerLevel world, BlockAkashicRecord record, ICircleComponent locus) {
        var stack = image.getStack();
        if (stack.isEmpty()) {
            locus.fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ICircleComponent.ControlFlow.Stop();
        }

        var top = stack.getLast();
        var rest = stack.dropRight(1);
        if (top instanceof PatternIota key) {
            var datum = record.lookupPattern(pos, key.getPattern(), world);
            rest = rest.appended(datum == null ? new NullIota() : datum);
        } else {
            if (rest.isEmpty()) {
                locus.fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(2, 1));
                return new ICircleComponent.ControlFlow.Stop();
            }
            if (!(rest.getLast() instanceof PatternIota key)) {
                locus.fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(rest.getLast(), 1, "pattern"));
                return new ICircleComponent.ControlFlow.Stop();
            }

            var caster = env.getCastingEntity() instanceof ServerPlayer player ? player : null;
            var forbidden = MishapOthersName.getTrueNameMishapFromDatum(world, top, caster);
            if (forbidden != null) {
                locus.fakeThrowMishap(pos, state, image, env, forbidden);
                return new ICircleComponent.ControlFlow.Stop();
            }
            rest = rest.dropRight(1);
            if (top instanceof NullIota) {
                clear(world, pos, key.getPattern());
            } else {
                record.addNewDatum(pos, world, key.getPattern(), top);
            }
        }

        var outgoing = locus.possibleExitDirections(pos, state, world);
        outgoing.remove(incoming.getOpposite());
        var exits = outgoing.stream().map(direction -> locus.exitPositionFromDirection(pos, direction)).toList();
        return new ICircleComponent.ControlFlow.Continue(image.copy(rest, image.getParenCount(), image.getParenthesized(),
            image.getEscapeNext(), image.getSimulateNext(), image.getOpsConsumed(), image.getComponents()), exits);
    }

    private static void clear(ServerLevel world, BlockPos record, HexPattern pattern) {
        var target = AkashicFloodfiller.floodFillFor(record, world, (pos, state, level) ->
            level.getBlockEntity(pos) instanceof BlockEntityAkashicBookshelf shelf && pattern.equals(shelf.getPattern()));
        if (target != null && world.getBlockEntity(target) instanceof BlockEntityAkashicBookshelf shelf) {
            shelf.clearIota();
        }
    }
}
