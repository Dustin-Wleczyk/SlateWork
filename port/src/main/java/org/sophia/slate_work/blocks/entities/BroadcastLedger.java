package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.casting.iota.GarbageIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.sophia.slate_work.SlateWork;

import java.util.HashMap;
import java.util.Map;

public final class BroadcastLedger extends SavedData {
    private record Entry(BlockPos pos, Iota value) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
            IotaType.TYPED_CODEC.fieldOf("iota").forGetter(Entry::value)
        ).apply(instance, Entry::new));
    }

    private final Map<BlockPos, Iota> publications = new HashMap<>();
    private static final Codec<BroadcastLedger> CODEC = Entry.CODEC.listOf().xmap(entries -> {
        var ledger = new BroadcastLedger();
        for (var entry : entries) ledger.publications.put(entry.pos(), entry.value());
        return ledger;
    }, ledger -> ledger.publications.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList());
    private static final SavedDataType<BroadcastLedger> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(SlateWork.MOD_ID, "broadcasts"), context -> new BroadcastLedger(), context -> CODEC);

    private static BroadcastLedger get(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(TYPE);
    }

    public static Iota read(ServerLevel world, BlockPos pos) {
        if (world.hasChunkAt(pos)) {
            return world.getBlockEntity(pos) instanceof BroadcasterLociEntity door ? door.getIota() : new GarbageIota();
        }
        var published = get(world).publications.get(pos);
        return published == null ? new GarbageIota() : published;
    }

    static void publish(ServerLevel world, BlockPos pos, Iota iota) {
        var ledger = get(world);
        var previous = ledger.publications.put(pos.immutable(), iota);
        if (!iota.equals(previous)) ledger.setDirty();
    }

    static void remove(ServerLevel world, BlockPos pos) {
        var ledger = get(world);
        if (ledger.publications.remove(pos) != null) ledger.setDirty();
    }
}
