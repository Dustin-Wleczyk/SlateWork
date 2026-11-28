package org.sophia.slate_work;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.addldata.ADMediaHolder;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.utils.MediaHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.sophia.slate_work.blocks.StorageLocusEntity;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;

import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

public final class HotbarCasting implements CastingEnvironmentComponent.PostCast, CastingEnvironmentComponent.ExtractMedia.Post {
    private static final Key<HotbarCasting> KEY = new Key<>() {};
    private final CircleCastEnv circle;
    private final HotbarLociEntity original;
    private final List<ItemStack> snapshot;

    public HotbarCasting(CircleCastEnv circle) {
        this.circle = circle;
        original = active(circle);
        snapshot = original == null ? List.of() : java.util.stream.IntStream.range(0, HotbarLociEntity.SLOT_COUNT)
            .mapToObj(slot -> original.items().getItem(slot).copy()).toList();
    }

    public static HotbarLociEntity active(CircleCastEnv circle) {
        return active(circle, circle.circleState().currentImage);
    }

    public static HotbarLociEntity active(CircleCastEnv circle, CastingImage image) {
        var pos = image.getComponent(SlateWork.HOTBAR_BINDING.get());
        return pos != null && circle.getWorld().hasChunkAt(pos)
                && circle.getWorld().getBlockEntity(pos) instanceof HotbarLociEntity hotbar ? hotbar : null;
    }

    @Override public Key<HotbarCasting> getKey() { return KEY; }

    @Override public void onPostCast(CastingImage image) {
        if (original == null || original.isRemoved()) return;
        for (int slot = 0; slot < snapshot.size(); slot++) {
            if (!ItemStack.matches(snapshot.get(slot), original.items().getItem(slot))) {
                original.sync();
                return;
            }
        }
    }

    @Override public long onExtractMedia(long cost, boolean simulate) {
        var hotbar = active(circle);
        if (cost <= 0 || hotbar == null) return cost;
        var sources = hotbar.orderedStacks().stream().filter(stack -> !stack.isEmpty())
                .map(HexAPI.instance()::findMediaHolder).filter(holder -> holder != null && holder.canProvide())
                .sorted((first, second) -> MediaHelper.compareMediaItem(first, second)).toList();
        for (ADMediaHolder source : sources) {
            cost -= MediaHelper.extractMedia(source, cost, false, simulate);
            if (cost <= 0) return 0;
        }
        return cost;
    }

    public static boolean withdrawFromVessels(CircleCastEnv circle, Predicate<ItemStack> matches, int count,
                                              boolean remove, IntPredicate withdrawRemainder) {
        var positions = circle.circleState().currentImage.getComponent(SlateWork.LOCI.get());
        if (positions == null || positions.isEmpty()) return withdrawRemainder.test(count);
        int remaining = count;
        try (var transaction = Transaction.openRoot()) {
            for (var pos : positions.stream().distinct().toList()) {
                if (remaining == 0) break;
                if (!circle.getWorld().hasChunkAt(pos) || !(circle.getWorld().getBlockEntity(pos) instanceof StorageLocusEntity vessel)) continue;
                var storage = vessel.storage();
                for (int slot = 0; slot < storage.size() && remaining != 0; slot++) {
                    var resource = storage.getResource(slot);
                    if (!resource.isEmpty() && matches.test(resource.toStack())) {
                        remaining -= storage.extract(slot, resource, remaining, transaction);
                    }
                }
            }
            if (remaining > 0 && !withdrawRemainder.test(remaining)) return false;
            if (remove) transaction.commit();
            return true;
        }
    }
}
