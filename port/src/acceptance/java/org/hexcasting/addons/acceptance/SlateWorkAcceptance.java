package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.BooleanIota;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.common.blocks.circles.BlockEntitySlate;
import at.petrak.hexcasting.common.lib.HexBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import io.netty.buffer.Unpooled;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sophia.slate_work.SlateWork;
import ram.talia.moreiotas.api.casting.iota.ItemStackIota;

import java.nio.file.Files;
import java.util.List;

@Mod("slate_work_acceptance")
public final class SlateWorkAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(SlateWorkAcceptance.class);
    private static final BlockPos IMPETUS = new BlockPos(4, 82, 4);
    private static final BlockPos VESSEL = IMPETUS.east();
    private static final BlockPos ACTION = VESSEL.south();
    private static final BlockPos RETURN = IMPETUS.south();
    private static final long COUNT = (long) Integer.MAX_VALUE + 12;
    private BlockEntityAbstractImpetus impetus;
    private boolean restoring;
    private boolean sawResult;
    private boolean savingActiveCircle;
    private int collectionRun;
    private ItemEntity candidate;
    private long expectedCount;
    private static final long STARTING_MEDIA = 3 * MediaConstants.DUST_UNIT;

    public SlateWorkAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var world = event.getServer().overworld();
            world.setChunkForced(0, 0, true);
            world.getChunk(0, 0);
            restoring = Files.exists(FMLPaths.GAMEDIR.get().resolve("capture.txt"));
            if (restoring) {
                impetus = (BlockEntityAbstractImpetus) world.getBlockEntity(IMPETUS);
                var state = impetus.getExecutionState();
                check(state != null && state.currentPos.equals(ACTION)
                                && state.currentImage.getComponent(SlateWork.LOCI.get()).equals(List.of(VESSEL))
                                && state.currentImage.getStack().getLast() instanceof ItemStackIota stored
                                && ItemStack.matches(stored.getItemStack(), paper("Transactional provenance").toStack(3)),
                        "native impetus restores its pending slate, locus component and B1 item stack from disk");
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            try {
                tick(event.getServer().overworld(), event.getServer().getTickCount());
            } catch (Throwable failure) {
                LOG.error("SLATEWORK ACCEPTANCE FAIL", failure);
                event.getServer().halt(false);
            }
        });
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    private void placeCircle(ServerLevel world) {
        for (var pos : List.of(IMPETUS, VESSEL, ACTION, RETURN)) {
            world.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        }
        world.setBlockAndUpdate(IMPETUS, HexBlocks.IMPETUS_RIGHTCLICK.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        world.setBlockAndUpdate(VESSEL, SlateWork.STORAGE.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        var slate = HexBlocks.SLATE.get().defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
        world.setBlockAndUpdate(ACTION, slate);
        world.setBlockAndUpdate(RETURN, slate);
        setAction(world, "get_storage");
    }

    @SuppressWarnings("unchecked")
    private void setAction(ServerLevel world, String path) {
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var action = actions.getValue(Identifier.fromNamespaceAndPath("slate_work", path));
        var blockEntity = (BlockEntitySlate) world.getBlockEntity(ACTION);
        blockEntity.pattern = action.prototype();
        blockEntity.setChanged();
    }

    private static ItemResource paper(String name) {
        return ItemResource.of(Items.PAPER).with(DataComponents.CUSTOM_NAME, Component.literal(name));
    }

    private void verifyStorage(ServerLevel world) {
        var storage = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
        check(storage != null && storage.size() == 16, "native item capability exposes 16 type slots");
        var resource = paper("Transactional provenance");
        if (!restoring) {
            try (var root = Transaction.openRoot()) {
                check(storage.insert(resource, Integer.MAX_VALUE, root) == Integer.MAX_VALUE
                        && storage.insert(resource, 12, root) == 12, "identical resources combine beyond int count");
                for (int i = 1; i < 16; i++) check(storage.insert(paper("Slot " + i), 1, root) == 1, "distinct stored component");
                check(storage.insert(paper("No free slot"), 1, root) == 0, "full locus rejects distinct variant");
                root.commit();
            }
        }
        try (var aborted = Transaction.openRoot()) {
            check(storage.extract(0, resource, 40, aborted) == 40
                    && storage.getAmountAsLong(0) == expectedCount - 40, "transaction observes pending debit");
        }
        check(storage.getAmountAsLong(0) == expectedCount && storage.getResource(0).equals(resource),
                "uncommitted debit restores exact component and 64-bit quantity");
    }

    private void tick(ServerLevel world, int tick) throws Exception {
        if (tick == 10) {
            var key = ResourceKey.create(Registries.RECIPE, Identifier.parse("slate_work:brainsweep/storage_loci_flay"));
            check(world.getServer().getRecipeManager().byKey(key).isPresent(), "original fisherman brainsweep recipe loads");
            if (!restoring) placeCircle(world);
            expectedCount = restoring ? COUNT + 36 : COUNT;
            verifyStorage(world);
            if (!restoring) beginReflection(world);
        } else if (tick > 10 && impetus != null) {
            var state = impetus.getExecutionState();
            if (savingActiveCircle) {
                check(state != null, "reflection circle remains active while approaching the next slate");
                if (state.currentPos.equals(ACTION)) {
                    check(state.currentImage.getComponent(SlateWork.LOCI.get()).equals(List.of(VESSEL)),
                            "active circle records the traversed vessel before writing");
                    impetus.setChanged();
                    finish(world);
                }
                return;
            }
            if (state != null && !sawResult && state.currentImage.getStack().size() == 2) {
                var stack = state.currentImage.getStack();
                check(stack.getLast() instanceof ListIota result
                        && result.getList().sameElements(List.of(new Vec3Iota(Vec3.atCenterOf(VESSEL)))),
                        "registered circle reflection returned the traversed vessel center");
                check(stack.get(0) instanceof ItemStackIota iota
                        && ItemStack.matches(iota.getItemStack(), paper("Transactional provenance").toStack(3)),
                        "circle kept a real MoreIotas stack with original count and components");
                check(state.currentImage.getComponent(SlateWork.LOCI.get()).equals(List.of(VESSEL)),
                        "native circle image holds the original registered locus component");
                var env = new CircleCastEnv(world, state);
                verifyPredicate(world, env);
                verifyRetrieval(world, env);
                verifySort(world, env);
                sawResult = true;
            }
            if (state == null && collectionRun == 0) {
                check(sawResult, "reflection circle finished with the expected stack");
                beginCollection(world, true);
            } else if (state == null && collectionRun == 1) {
                var storage = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
                check(!candidate.isAlive() && storage.getAmountAsLong(0) == expectedCount + 3
                        && impetus.getMedia() == STARTING_MEDIA - MediaConstants.DUST_UNIT / 8,
                        "paid collection mismatch, entity alive " + candidate.isAlive() + ", position " + candidate.position()
                                + ", quantity " + storage.getAmountAsLong(0) + ", media " + impetus.getMedia()
                                + ", impetus data " + impetus.saveWithoutMetadata(world.registryAccess()));
                expectedCount += 3;
                beginCollection(world, false);
            } else if (state == null && collectionRun == 2) {
                var storage = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
                check(candidate.isAlive() && candidate.getItem().getCount() == 3
                        && storage.getAmountAsLong(0) == expectedCount
                        && impetus.getMedia() == STARTING_MEDIA - MediaConstants.DUST_UNIT / 8,
                        "full vessel preserves an unmatched item entity and the original per-vessel spell price");
                candidate.discard();
                setAction(world, "get_storage");
                check(sawResult, "circle finished after observing its registered pattern");
                if (restoring) {
                    verifyDrop(world);
                    finish(world);
                } else {
                    savingActiveCircle = true;
                    beginReflection(world);
                }
            }
            check(tick < 240, "circle timed out");
        }
    }

    @SuppressWarnings("unchecked")
    private void verifyPredicate(ServerLevel world, CircleCastEnv env) throws Exception {
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var registered = actions.getValue(Identifier.parse("slate_work:check_item"));
        var escape = new PatternIota(actions.getValue(Identifier.parse("hexcasting:escape")).prototype());
        var equality = new PatternIota(actions.getValue(Identifier.parse("hexcasting:equals")).prototype());
        var preserved = new DoubleIota(11);
        var desired = ItemStackIota.createFiltered(paper("Slot 5").toStack());
        var predicate = new ListIota(List.of(escape, desired, equality));
        var initial = new CastingImage();
        var input = initial.copy(initial.getStack().appended(preserved).appended(predicate),
                0, initial.getParenthesized(), false, false, 0, initial.getComponents());

        var live = new CastingVM(input, env);
        var resolution = live.queueExecuteAndWrapIota(new PatternIota(registered.prototype()), world).getResolutionType();
        check(resolution.getSuccess() && live.getImage().getStack().sameElements(List.of(preserved, new BooleanIota(true))),
                "registered predicate result " + resolution + ", " + live.getImage().getStack()
                        + ", impetus " + impetus.saveWithoutMetadata(world.registryAccess()));

        var absent = ItemStackIota.createFiltered(paper("Absent match").toStack());
        var absentInput = input.copy(initial.getStack().appended(preserved).appended(new ListIota(List.of(escape, absent, equality))),
                0, initial.getParenthesized(), false, false, 0, initial.getComponents());
        var missing = new CastingVM(absentInput, env);
        check(missing.queueExecuteAndWrapIota(new PatternIota(registered.prototype()), world).getResolutionType().getSuccess()
                && missing.getImage().getStack().sameElements(List.of(preserved, new BooleanIota(false))),
                "predicate exhausts the full vessel and restores the prior stack on a false result");

        var ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess());
        var file = FMLPaths.GAMEDIR.get().resolve("check-items.dat");
        SpellContinuation continuation;
        CastingImage image;
        if (restoring) {
            var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            continuation = SpellContinuation.getCODEC().parse(ops, data.get("continuation")).getOrThrow();
            image = CastingImage.getCODEC().parse(ops, data.get("image")).getOrThrow();
        } else {
            var queued = registered.action().operate(env, input, SpellContinuation.Done.INSTANCE);
            continuation = queued.getNewContinuation();
            image = queued.getNewImage();
            var data = new CompoundTag();
            data.put("continuation", SpellContinuation.getCODEC().encodeStart(ops, continuation).getOrThrow());
            data.put("image", CastingImage.getCODEC().encodeStart(ops, image).getOrThrow());
            NbtIo.writeCompressed(data, file);
        }
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            SpellContinuation.getSTREAM_CODEC().encode(buffer, continuation);
            continuation = SpellContinuation.getSTREAM_CODEC().decode(buffer);
        } finally {
            buffer.release();
        }
        var vm = new CastingVM(image, env);
        int steps = 0;
        while (continuation instanceof SpellContinuation.NotDone next) {
            check(++steps < 80, "predicate frame terminates within the vessel size");
            var result = next.getFrame().evaluate(next.getNext(), world, vm);
            check(result.getResolutionType().getSuccess(), "restored predicate frame advanced");
            if (result.getNewData() != null) vm.setImage(result.getNewData());
            continuation = result.getContinuation();
        }
        check(steps > 6 && vm.getImage().getStack().sameElements(List.of(preserved, new BooleanIota(true))),
                "actual queued predicate frame restores native typed disk/stream state and resumes");
    }

    @SuppressWarnings("unchecked")
    private void verifyRetrieval(ServerLevel world, CircleCastEnv env) throws Exception {
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var registered = actions.getValue(Identifier.parse("slate_work:get_item"));
        var output = Vec3.atCenterOf(VESSEL).add(0, 0.3, 0);
        var storage = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
        var resource = paper("Slot 5");
        try (var transfer = Transaction.openRoot()) {
            check(storage.insert(5, resource, 70, transfer) == 70, "seed a two-stack retrieval");
            transfer.commit();
        }

        var base = new DoubleIota(13);
        var initial = new CastingImage();
        var desired = ItemStackIota.createFiltered(resource.toStack(71));
        var input = retrievalImage(actions, initial, base, desired, output);
        var cost = MediaConstants.DUST_UNIT / 4;
        var pattern = new PatternIota(registered.prototype());

        impetus.setMedia(cost - 1);
        var unpaid = new CastingVM(input, env);
        check(!unpaid.queueExecuteAndWrapIota(pattern, world).getResolutionType().getSuccess()
                && impetus.getMedia() == 0 && storage.getAmountAsLong(5) == 71, "native insufficient-media mishap takes remaining media and preserves inventory");

        impetus.setMedia(STARTING_MEDIA);
        var denied = new CastingVM(retrievalImage(actions, initial, base, desired, output.add(64, 0, 0)), env);
        check(!denied.queueExecuteAndWrapIota(pattern, world).getResolutionType().getSuccess()
                && impetus.getMedia() == STARTING_MEDIA - cost && storage.getAmountAsLong(5) == 71, "retrieval checks output ambit before debiting inventory");

        impetus.setMedia(STARTING_MEDIA);
        if (restoring) {
            var ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess());
            var file = FMLPaths.GAMEDIR.get().resolve("get-items.dat");
            var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            var continuation = SpellContinuation.getCODEC().parse(ops, data.get("continuation")).getOrThrow();
            var image = CastingImage.getCODEC().parse(ops, data.get("image")).getOrThrow();
            var vm = new CastingVM(image, env);
            int steps = 0;
            while (continuation instanceof SpellContinuation.NotDone next) {
                check(++steps < 250, "saved retrieval terminates");
                var result = next.getFrame().evaluate(next.getNext(), world, vm);
                check(result.getResolutionType().getSuccess(), "saved retrieval advances");
                if (result.getNewData() != null) vm.setImage(result.getNewData());
                result.getSideEffects().forEach(effect -> effect.performEffect(vm));
                continuation = result.getContinuation();
            }
            check(vm.getImage().getStack().sameElements(List.of(base))
                    && impetus.getMedia() == STARTING_MEDIA, "resuming a paid retrieval does not charge a second time");
        } else {
            var queued = registered.action().operate(env, input, SpellContinuation.Done.INSTANCE);
            var paid = new CastingVM(queued.getNewImage(), env);
            queued.getSideEffects().forEach(effect -> effect.performEffect(paid));
            check(impetus.getMedia() == STARTING_MEDIA - cost, "the queued continuation has already paid");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
            SpellContinuation continuation;
            try {
                SpellContinuation.getSTREAM_CODEC().encode(buffer, queued.getNewContinuation());
                continuation = SpellContinuation.getSTREAM_CODEC().decode(buffer);
            } finally {
                buffer.release();
            }
            var data = new CompoundTag();
            var ops = RegistryOps.create(NbtOps.INSTANCE, world.registryAccess());
            data.put("continuation", SpellContinuation.getCODEC().encodeStart(ops, continuation).getOrThrow());
            data.put("image", CastingImage.getCODEC().encodeStart(ops, queued.getNewImage()).getOrThrow());
            NbtIo.writeCompressed(data, FMLPaths.GAMEDIR.get().resolve("get-items.dat"));

            impetus.setMedia(STARTING_MEDIA);
            var live = new CastingVM(input, env);
            check(live.queueExecuteAndWrapIota(pattern, world).getResolutionType().getSuccess()
                    && live.getImage().getStack().sameElements(List.of(base))
                    && impetus.getMedia() == STARTING_MEDIA - cost, "registered retrieval returns its base stack and exact price");
        }

        var found = world.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(output, 1, 1, 1));
        check(found.size() == 2 && found.stream().allMatch(entity -> resource.matches(entity.getItem()))
                && found.stream().mapToInt(entity -> entity.getItem().getCount()).sorted().boxed().toList().equals(List.of(6, 64))
                && storage.getAmountAsLong(5) == 1 && storage.getAmountAsLong(0) == expectedCount,
                "retrieval spawns two legal component-bearing stacks and skips every nonmatching vessel slot");
        found.forEach(ItemEntity::discard);
    }

    private static CastingImage retrievalImage(Registry<ActionRegistryEntry> actions, CastingImage initial,
                                                Iota base, Iota desired, Vec3 output) {
        var escape = new PatternIota(actions.getValue(Identifier.parse("hexcasting:escape")).prototype());
        var equality = new PatternIota(actions.getValue(Identifier.parse("hexcasting:equals")).prototype());
        var branch = new PatternIota(actions.getValue(Identifier.parse("hexcasting:if")).prototype());
        var eval = new PatternIota(actions.getValue(Identifier.parse("hexcasting:eval")).prototype());
        var yes = new ListIota(List.of(escape, new DoubleIota(70), escape, new Vec3Iota(output), escape, new BooleanIota(true)));
        var no = new ListIota(List.of(escape, new BooleanIota(false)));
        var predicate = new ListIota(List.of(escape, desired, equality, escape, yes, escape, no, branch, eval));
        return initial.copy(initial.getStack().appended(base).appended(predicate),
                0, initial.getParenthesized(), false, false, 0, initial.getComponents());
    }

    @SuppressWarnings("unchecked")
    private void verifySort(ServerLevel world, CircleCastEnv env) {
        var second = VESSEL.offset(2, 0, 0);
        if (!restoring) {
            world.setBlockAndUpdate(second.below(), Blocks.STONE.defaultBlockState());
            world.setBlockAndUpdate(second, SlateWork.STORAGE.get().defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
        }
        var primary = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
        var secondary = world.getCapability(Capabilities.Item.BLOCK, second, Direction.UP);
        var combined = paper("Transactional provenance");
        var other = paper("Second vessel");
        if (restoring) check(secondary.getResource(0).equals(other) && secondary.getAmountAsLong(0) == 9
                && secondary.getAmountAsLong(5) == 0, "compacted second vessel survived a JVM restart");

        try (var transfer = Transaction.openRoot()) {
            if (!restoring) check(secondary.insert(9, other, 9, transfer) == 9, "seed a nonmatching variant at a sparse slot");
            check(secondary.insert(5, combined, 33, transfer) == 33, "seed a duplicate in the second vessel");
            transfer.commit();
        }
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var pattern = new PatternIota(actions.getValue(Identifier.parse("slate_work:sort_items")).prototype());
        var state = env.circleState();
        var current = state.currentImage;
        state.currentImage = current.withComponent(SlateWork.LOCI.get(), List.of(VESSEL, second, VESSEL));
        var cost = 5 * MediaConstants.CRYSTAL_UNIT;
        try {
            impetus.setMedia(cost - 1);
            var denied = new CastingVM(new CastingImage(), env);
            check(!denied.queueExecuteAndWrapIota(pattern, world).getResolutionType().getSuccess()
                    && primary.getAmountAsLong(0) == expectedCount && secondary.getAmountAsLong(5) == 33,
                    "unpaid sort cannot alter either vessel");
            impetus.setMedia(cost + 10);
            var paid = new CastingVM(new CastingImage(), env);
            check(paid.queueExecuteAndWrapIota(pattern, world).getResolutionType().getSuccess()
                    && impetus.getMedia() == 10 && paid.getImage().getStack().isEmpty()
                    && primary.getResource(0).equals(combined) && primary.getAmountAsLong(0) == expectedCount + 33
                    && secondary.getResource(0).equals(other) && secondary.getAmountAsLong(0) == 9
                    && secondary.getAmountAsLong(5) == 0 && secondary.getAmountAsLong(9) == 0,
                    "paid sort combines the exact long quantity, packs a later vessel, and ignores duplicate locus visits");
            expectedCount += 33;
        } finally {
            state.currentImage = current;
        }
    }

    private void beginReflection(ServerLevel world) {
        impetus = (BlockEntityAbstractImpetus) world.getBlockEntity(IMPETUS);
        impetus.startExecution(null);
        var state = impetus.getExecutionState();
        check(state != null, "actual Hex Casting impetus recognized a closed spell circle");
        var stack = paper("Transactional provenance").toStack(3);
        var image = state.currentImage;
        state.currentImage = image.copy(image.getStack().appended(ItemStackIota.createFiltered(stack)),
                image.getParenCount(), image.getParenthesized(), image.getEscapeNext(), image.getSimulateNext(),
                image.getOpsConsumed(), image.getComponents());
    }

    private void finish(ServerLevel world) throws Exception {
        var profile = FMLPaths.GAMEDIR.get();
        if (!restoring) Files.writeString(profile.resolve("capture.txt"), "storage vessel and active spell circle captured");
        LOG.info(restoring ? "SLATEWORK STORAGE RESTART PASS" : "SLATEWORK STORAGE CAPTURE PASS");
        Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
        world.getServer().halt(false);
    }

    private void beginCollection(ServerLevel world, boolean matching) {
        collectionRun++;
        setAction(world, "store_item");
        impetus.setMedia(STARTING_MEDIA);
        var stack = paper(matching ? "Transactional provenance" : "No free slot").toStack(3);
        var pos = Vec3.atCenterOf(VESSEL).add(0, 0.3, 0);
        candidate = new ItemEntity(world, pos.x, pos.y, pos.z, stack, 0, 0, 0);
        candidate.setNoGravity(true);
        candidate.setNeverPickUp();
        check(world.addFreshEntity(candidate), "spawn native item entity inside the circle bounds");
        impetus.startExecution(null);
        var state = impetus.getExecutionState();
        check(state != null, "actual impetus starts charged collection circle");
        var image = state.currentImage;
        state.currentImage = image.copy(image.getStack().appended(new EntityIota(candidate)),
                image.getParenCount(), image.getParenthesized(), image.getEscapeNext(), image.getSimulateNext(),
                image.getOpsConsumed(), image.getComponents());
    }

    private void verifyDrop(ServerLevel world) {
        world.destroyBlock(VESSEL, true);
        var drops = world.getEntitiesOfClass(ItemEntity.class, new AABB(VESSEL).inflate(1));
        check(drops.size() == 1 && drops.getFirst().getItem().is(SlateWork.STORAGE.get().asItem())
                && drops.getFirst().getItem().has(DataComponents.BLOCK_ENTITY_DATA),
                "breaking the restored vessel drops one data-bearing vessel and conserves contents");
        var item = drops.getFirst().getItem();
        world.setBlockAndUpdate(VESSEL, SlateWork.STORAGE.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        check(BlockItem.updateCustomBlockEntityTag(world, null, VESSEL, item), "native placement restores vessel data");
        var storage = world.getCapability(Capabilities.Item.BLOCK, VESSEL, Direction.UP);
        check(storage != null && storage.getAmountAsLong(0) == expectedCount
                && storage.getResource(0).equals(paper("Transactional provenance")), "restored dropped contents match");
    }
}
