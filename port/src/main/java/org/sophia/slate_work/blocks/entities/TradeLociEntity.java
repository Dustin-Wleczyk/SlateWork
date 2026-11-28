package org.sophia.slate_work.blocks.entities;

import at.petrak.hexcasting.api.block.HexBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.sophia.slate_work.SlateWork;

import java.util.List;
import java.util.function.Predicate;

public final class TradeLociEntity extends HexBlockEntity {
    private static final long RESTOCK_INTERVAL = 13_000;
    private static final VillagerData EMPTY_JOB = new VillagerData(
        BuiltInRegistries.VILLAGER_TYPE.getOrThrow(VillagerData.DEFAULT_TYPE),
        BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.NITWIT), 1);

    private VillagerData villagerData = EMPTY_JOB;
    private MerchantOffers offers = new MerchantOffers();
    private int xp;
    private long lastRestockTime = -1;
    private long lastRestockClock = Long.MIN_VALUE;

    public TradeLociEntity(BlockPos pos, BlockState state) {
        super(SlateWork.TRADE_ENTITY.get(), pos, state);
    }

    public List<MerchantOffer> getOffers() {
        return List.copyOf(offers);
    }

    public VillagerData getVillagerData() {
        return villagerData;
    }

    public int getExperience() {
        return xp;
    }

    public void exchangeMind(ServerLevel world, Villager villager) {
        if (!villager.isAlive() || villager.isTrading() || villager.level() != world || level != world) return;
        var incoming = villager.getOffers().copy();
        var incomingData = villager.getVillagerData();
        int incomingXp = villager.getVillagerXp();

        villager.setVillagerData(villagerData);
        villager.setOffers(offers);
        villager.setVillagerXp(xp);

        offers = incoming;
        villagerData = incomingData;
        xp = incomingXp;
        lastRestockTime = world.getGameTime();
        lastRestockClock = world.getOverworldClockTime();
        sync();
    }

    public boolean trade(ServerLevel world, int index, List<ResourceHandler<ItemResource>> vessels) {
        var offer = offers.get(index);
        if (offer.isOutOfStock() || offer.getResult().isEmpty()) return false;
        var result = offer.assemble();
        int nextXp = (int) Math.clamp((long) xp + offer.getXp(), 0, Integer.MAX_VALUE);
        try (var transaction = Transaction.openRoot()) {
            if (!pay(vessels, offer, transaction)
                || !VesselTransfers.insert(vessels, ItemResource.of(result), result.getCount(), transaction)) return false;
            transaction.commit();
        }
        offer.increaseUses();
        xp = nextXp;
        levelUp(world);
        sync();
        return true;
    }

    private static boolean pay(List<ResourceHandler<ItemResource>> vessels, MerchantOffer offer, TransactionContext transaction) {
        Predicate<ItemResource> first = matches(offer.getItemCostA());
        int firstCount = offer.getCostA().getCount();
        var second = offer.getItemCostB();
        if (second.isEmpty()) return VesselTransfers.extract(vessels, first, firstCount, transaction) == 0;

        Predicate<ItemResource> secondMatch = matches(second.get());
        // Spend resources exclusive to a price before drawing from the shared pool.
        long firstRemaining = VesselTransfers.extract(vessels, first.and(secondMatch.negate()), firstCount, transaction);
        long secondRemaining = VesselTransfers.extract(vessels, secondMatch.and(first.negate()), second.get().count(), transaction);
        return VesselTransfers.extract(vessels, first.and(secondMatch), firstRemaining + secondRemaining, transaction) == 0;
    }

    private static Predicate<ItemResource> matches(ItemCost cost) {
        return item -> cost.test(item.toStack(1));
    }

    private void levelUp(ServerLevel world) {
        int level = villagerData.level();
        if (!VillagerData.canLevelUp(level) || xp < VillagerData.getMaxXpPerLevel(level)) return;
        villagerData = villagerData.withLevel(level + 1);
        // An unspawned villager lets vanilla select and assemble the level's datapack offers.
        var template = EntityTypes.VILLAGER.create(world, EntitySpawnReason.LOAD);
        if (template != null) {
            template.setPos(Vec3.atCenterOf(getBlockPos()));
            template.setVillagerData(villagerData);
            template.setVillagerXp(xp);
            offers.addAll(template.getOffers());
        }
    }

    public void restock(ServerLevel world) {
        for (var offer : offers) {
            offer.updateDemand();
            offer.resetUses();
        }
        lastRestockTime = world.getGameTime();
        lastRestockClock = world.getOverworldClockTime();
        sync();
    }

    public static void tick(ServerLevel world, TradeLociEntity entity) {
        if (entity.offers.isEmpty()) return;
        long now = world.getGameTime();
        long last = entity.lastRestockTime;
        long clock = world.getOverworldClockTime();
        boolean restockBoundary = clock % RESTOCK_INTERVAL == 0 && clock != entity.lastRestockClock;
        if (now != last && (restockBoundary || now - last >= RESTOCK_INTERVAL)) {
            entity.restock(world);
        }
    }

    @Override protected void loadModData(ValueInput input) {
        villagerData = input.read("data", VillagerData.CODEC).orElse(EMPTY_JOB);
        offers = new MerchantOffers();
        input.read("offers", MerchantOffer.CODEC.listOf()).ifPresent(offers::addAll);
        xp = input.getIntOr("xp", 0);
        lastRestockTime = input.getLongOr("LastRestockTime", -1);
        lastRestockClock = input.getLongOr("LastRestockClock", Long.MIN_VALUE);
    }

    @Override protected void saveModData(ValueOutput output) {
        output.store("data", VillagerData.CODEC, villagerData);
        output.store("offers", MerchantOffer.CODEC.listOf(), offers);
        output.putInt("xp", xp);
        output.putLong("LastRestockTime", lastRestockTime);
        output.putLong("LastRestockClock", lastRestockClock);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel world) {
            var stack = new ItemStack(SlateWork.TRADE.get());
            var data = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
            saveCustomOnly(data);
            BlockItem.setBlockEntityData(stack, getType(), data);
            Block.popResource(world, pos, stack);
        }
    }
}
