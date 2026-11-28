package org.sophia.slate_work.blocks.entities;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.List;
import java.util.function.Predicate;

final class VesselTransfers {
    private VesselTransfers() {}

    static long extract(List<ResourceHandler<ItemResource>> vessels, Predicate<ItemResource> matches,
                        long needed, TransactionContext transaction) {
        for (var vessel : vessels) {
            for (int slot = 0; slot < vessel.size() && needed > 0; slot++) {
                var resource = vessel.getResource(slot);
                if (resource.isEmpty() || !matches.test(resource)) continue;
                while (needed > 0) {
                    int moved = vessel.extract(slot, resource, (int) Math.min(needed, Integer.MAX_VALUE), transaction);
                    if (moved == 0) break;
                    needed -= moved;
                }
            }
            if (needed == 0) break;
        }
        return needed;
    }

    static boolean insert(List<ResourceHandler<ItemResource>> vessels, ItemResource resource,
                          long needed, TransactionContext transaction) {
        for (boolean useEmptySlots : List.of(false, true)) {
            for (var vessel : vessels) {
                for (int slot = 0; slot < vessel.size(); slot++) {
                    var held = vessel.getResource(slot);
                    if (useEmptySlots ? !held.isEmpty() : !held.equals(resource)) continue;
                    while (needed > 0) {
                        int moved = vessel.insert(slot, resource, (int) Math.min(needed, Integer.MAX_VALUE), transaction);
                        if (moved == 0) break;
                        needed -= moved;
                    }
                    if (needed == 0) return true;
                }
            }
        }
        return false;
    }
}
