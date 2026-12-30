package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota;
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs;
import at.petrak.hexcasting.common.blocks.circles.directrix.BlockBooleanDirectrix;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.sophia.slate_work.MissingStorage;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.TradeLociEntity;

import java.util.List;

public final class TradeLoci extends BlockBooleanDirectrix implements EntityBlock {
    public TradeLoci(Properties properties) { super(properties); }

    @Override public TradeLociEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TradeLociEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (type != SlateWork.TRADE_ENTITY.get() || !(world instanceof ServerLevel server)) return null;
        return (level, pos, block, entity) -> TradeLociEntity.tick(server, (TradeLociEntity) entity);
    }

    @Override
    public ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming, BlockPos pos,
                                         BlockState state, ServerLevel world) {
        if (!(world.getBlockEntity(pos) instanceof TradeLociEntity merchant)) return new ControlFlow.Stop();
        var stack = image.getStack();
        if (stack.isEmpty()) {
            var candidates = world.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(10),
                villager -> villager.isAlive() && !villager.isTrading());
            if (!candidates.isEmpty()) merchant.exchangeMind(world, candidates.getFirst());
            fakeThrowMishap(pos, state, image, env, new MishapNotEnoughArgs(1, 0));
            return new ControlFlow.Stop();
        }
        var value = stack.getLast();
        if (!(value instanceof DoubleIota number)) {
            fakeThrowMishap(pos, state, image, env, MishapInvalidIota.ofType(value, 0, "double"));
            return new ControlFlow.Stop();
        }
        double selection = number.getDouble();
        long index = Math.round(selection);
        int offerCount = merchant.getOffers().size();
        if (!Double.isFinite(selection) || index < 0 || index >= offerCount) {
            fakeThrowMishap(pos, state, image, env,
                MishapInvalidIota.of(value, 0, "double.between", offerCount - 1, 0));
            return new ControlFlow.Stop();
        }
        var positions = image.getComponent(SlateWork.LOCI.get());
        var vessels = positions == null ? List.<StorageLocusEntity>of() : positions.stream().distinct()
            .map(world::getBlockEntity).filter(StorageLocusEntity.class::isInstance)
            .map(StorageLocusEntity.class::cast).toList();
        if (vessels.isEmpty()) {
            fakeThrowMishap(pos, state, image, env, new MissingStorage());
            return new ControlFlow.Stop();
        }

        boolean traded = merchant.trade(world, (int) index, vessels.stream().map(StorageLocusEntity::storage).toList());
        world.setBlockAndUpdate(pos, state.setValue(STATE, traded ? State.TRUE : State.FALSE));
        var facing = state.getValue(FACING);
        return new ControlFlow.Continue(image, List.of(exitPositionFromDirection(pos, traded ? facing : facing.getOpposite())));
    }
}
