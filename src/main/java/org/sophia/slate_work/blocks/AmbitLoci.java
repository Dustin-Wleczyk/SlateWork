package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia;
import at.petrak.hexcasting.api.misc.MediaConstants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.sophia.slate_work.SlateWork;

import java.util.EnumSet;

public final class AmbitLoci extends BlockCircleComponent {
    public AmbitLoci(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ENERGIZED, false));
    }

    @Override public Direction normalDir(BlockPos pos, BlockState state, Level world, int depth) { return Direction.UP; }
    @Override public float particleHeight(BlockPos pos, BlockState state, Level world) { return 0.5F; }
    @Override public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel world) {
        return true;
    }

    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level world) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        var stack = image.getStack();
        if (stack.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        var top = stack.getLast();
        if (!(top instanceof Vec3Iota vector) || !validOffset(vector.getVec3())) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(top, 0, "vector"));
            return new ControlFlow.Stop();
        }

        var type = SlateWork.AMBIT_EXTENSION.get();
        var previous = image.getComponent(type);
        if (previous == null) previous = Extension.NONE;
        var offset = vector.getVec3();
        Extension next;
        long cost;
        try {
            next = previous.add((int) offset.x, (int) offset.y, (int) offset.z);
            long before = previous.distance();
            long after = next.distance();
            cost = Math.multiplyExact(Math.multiplyExact(after - before, after + before), MediaConstants.DUST_UNIT);
        } catch (ArithmeticException overflow) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughMedia(Long.MAX_VALUE));
            return new ControlFlow.Stop();
        }
        if (cost > 0 && (env.extractMedia(cost, true) > 0 || env.extractMedia(cost, false) > 0)) {
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughMedia(cost));
            return new ControlFlow.Stop();
        }

        var nextImage = image.withComponent(type, next);
        nextImage = nextImage.copy(stack.init(), nextImage.getParenCount(), nextImage.getParenthesized(),
                nextImage.getEscapeNext(), nextImage.getSimulateNext(), nextImage.getOpsConsumed(), nextImage.getComponents());
        var exits = possibleExitDirections(pos, state, world);
        exits.remove(incoming.getOpposite());
        return new ControlFlow.Continue(nextImage, exits.stream().map(dir -> exitPositionFromDirection(pos, dir)).toList());
    }

    private static boolean validOffset(Vec3 offset) {
        return validOffset(offset.x) && validOffset(offset.y) && validOffset(offset.z);
    }

    private static boolean validOffset(double value) {
        return value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE;
    }

    public record Extension(BlockPos positive, BlockPos negative) {
        private static final Extension NONE = new Extension(BlockPos.ZERO, BlockPos.ZERO);
        public static final Codec<Extension> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("positive").forGetter(Extension::positive),
                BlockPos.CODEC.fieldOf("negative").forGetter(Extension::negative)
        ).apply(instance, Extension::new));
        private static final StreamCodec<ByteBuf, BlockPos> OFFSET_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BlockPos::getX, ByteBufCodecs.VAR_INT, BlockPos::getY,
                ByteBufCodecs.VAR_INT, BlockPos::getZ, BlockPos::new);
        public static final StreamCodec<ByteBuf, Extension> STREAM_CODEC = StreamCodec.composite(
                OFFSET_CODEC, Extension::positive, OFFSET_CODEC, Extension::negative, Extension::new);

        private Extension add(int x, int y, int z) {
            return new Extension(addExact(positive, Math.max(0, x), Math.max(0, y), Math.max(0, z)),
                    addExact(negative, Math.min(0, x), Math.min(0, y), Math.min(0, z)));
        }

        private static BlockPos addExact(BlockPos origin, int x, int y, int z) {
            return new BlockPos(Math.addExact(origin.getX(), x), Math.addExact(origin.getY(), y),
                    Math.addExact(origin.getZ(), z));
        }

        private long distance() {
            return (long) positive.getX() + positive.getY() + positive.getZ()
                    - negative.getX() - negative.getY() - negative.getZ();
        }

        private AABB extend(AABB bounds) {
            return new AABB(bounds.minX + negative.getX(), bounds.minY + negative.getY(), bounds.minZ + negative.getZ(),
                    bounds.maxX + positive.getX(), bounds.maxY + positive.getY(), bounds.maxZ + positive.getZ());
        }
    }

    public record Range(CircleCastEnv circle) implements CastingEnvironmentComponent.IsVecInRange {
        private static final Key<Range> KEY = new Key<>() {};
        @Override public Key<Range> getKey() { return KEY; }

        @Override
        public boolean onIsVecInRange(Vec3 vec, boolean current) {
            if (current) return true;
            var state = circle.circleState();
            var extension = state.currentImage.getComponent(SlateWork.AMBIT_EXTENSION.get());
            return extension != null && extension.extend(state.bounds.aabb()).contains(vec);
        }
    }
}
