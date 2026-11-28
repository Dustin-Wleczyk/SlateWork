package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.sophia.slate_work.SlateWork;

public final class BroadcasterLociEntity extends HexBlockEntity {
    private Iota iota = new NullIota();

    public BroadcasterLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.BROADCASTER_ENTITY.get(), pos, state);
    }

    public Iota getIota() { return iota; }

    public void publish(ServerLevel world, Iota value) {
        iota = value;
        BroadcastLedger.publish(world, getBlockPos(), value);
        sync();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) BroadcastLedger.publish(world, getBlockPos(), iota);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel world) BroadcastLedger.remove(world, pos);
    }

    @Override protected void loadModData(ValueInput input) {
        iota = input.read("iota", IotaType.TYPED_CODEC).orElseGet(NullIota::new);
    }

    @Override protected void saveModData(ValueOutput output) {
        output.store("iota", IotaType.TYPED_CODEC, iota);
    }
}
