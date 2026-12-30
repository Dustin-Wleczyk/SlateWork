package org.sophia.slate_work.blocks;

import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import com.google.common.collect.HashMultimap;
import com.mojang.authlib.GameProfile;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;

import java.util.ArrayList;
import java.util.UUID;

final class DreamerUse {
    private static final int REACH = 10;
    private static final double ENTITY_MARGIN = 0.4;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;
    private static final GameProfile PROFILE = new GameProfile(
        UUID.fromString("98b84926-2334-433d-9ee1-b069a69d91b4"), "[Synthetic Dreamer]");

    private DreamerUse() {}

    static void perform(ServerLevel world, CircleCastEnv env, BlockPos pos, Direction direction, boolean useItem,
                        HotbarLociEntity hotbar) {
        var center = Vec3.atCenterOf(pos);
        var step = Vec3.atLowerCornerOf(direction.getUnitVec3i());
        double limit = loadedDistance(world, pos, direction);
        if (limit < 1) return;
        var start = center.add(step);
        var end = center.add(step.scale(limit));
        var actor = new Actor(world);
        actor.setPos(start.subtract(0, actor.getEyeHeight(), 0));
        actor.lookAt(EntityAnchorArgument.Anchor.EYES, end);
        double range = start.distanceTo(end);
        actor.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).setBaseValue(range);
        actor.getAttribute(Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(range);
        var inventory = actor.getInventory();
        inventory.setSelectedSlot(hotbar.selected());

        // Lend the six stacks to the native player inventory during the synchronous action.
        // This also lets Minecraft place ammo and container remainders in their normal slots.
        for (int slot = 0; slot < HotbarLociEntity.SLOT_COUNT; slot++) {
            inventory.setItem(slot, hotbar.items().removeItemNoUpdate(slot));
        }
        try {
            if (!useItem) {
                var attributes = HashMultimap.<Holder<Attribute>, AttributeModifier>create();
                actor.getMainHandItem().forEachModifier(EquipmentSlot.MAINHAND, attributes::put);
                actor.getAttributes().addTransientAttributeModifiers(attributes);
            }
            interact(world, env, actor, start, end, useItem);
        } finally {
            try {
                actor.stopUsingItem();
            } finally {
                try {
                    returnInventory(world, pos, hotbar, actor);
                } finally {
                    actor.discard();
                }
            }
        }
    }

    private static double loadedDistance(ServerLevel world, BlockPos pos, Direction direction) {
        for (int step = 1; step <= REACH; step++) {
            var target = pos.relative(direction, step);
            if (world.isOutsideBuildHeight(target) || !world.hasChunkAt(target)) return step - 0.51;
        }
        return REACH;
    }

    private static void interact(ServerLevel world, CircleCastEnv env, Actor actor, Vec3 start, Vec3 end, boolean useItem) {
        var block = world.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, actor));
        var endOfSight = block.getLocation();
        var entity = ProjectileUtil.getEntityHitResult(world, actor, start, endOfSight,
            new AABB(start, endOfSight).inflate(ENTITY_MARGIN),
            target -> target.isPickable() && !target.isSpectator() && (useItem || target.isAttackable()),
            (float) ENTITY_MARGIN);
        if (entity != null) {
            var target = entity.getEntity();
            var targetPos = target.blockPosition();
            if (!world.mayInteract(actor, targetPos) || !env.hasEditPermissionsAt(targetPos)) return;
            if (!useItem) {
                if (!(target instanceof Player player) || actor.canHarmPlayer(player)) {
                    actor.attack(target);
                }
                return;
            }
            var result = actor.interactOn(target, HAND, entity.getLocation().subtract(target.position()));
            if (result != InteractionResult.PASS) return;
        }
        if (!useItem) return;
        if (block.getType() == HitResult.Type.BLOCK) {
            var target = block.getBlockPos();
            if (!world.mayInteract(actor, target) || !env.hasEditPermissionsAt(target)) return;
            var stack = actor.getMainHandItem();
            var result = actor.gameMode.useItemOn(actor, world, stack, HAND, block);
            if (result != InteractionResult.PASS) return;
        }
        actor.gameMode.useItem(actor, world, actor.getMainHandItem(), HAND);
    }

    private static void returnInventory(ServerLevel world, BlockPos pos, HotbarLociEntity hotbar, Actor actor) {
        var inventory = actor.getInventory();
        var extras = new ArrayList<ItemStack>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.removeItemNoUpdate(slot);
            if (stack.isEmpty()) continue;
            if (!hotbar.isRemoved() && slot < HotbarLociEntity.SLOT_COUNT && hotbar.items().getItem(slot).isEmpty()) {
                hotbar.items().setItem(slot, stack);
            } else {
                extras.add(stack);
            }
        }
        for (var extra : extras) {
            if (!hotbar.isRemoved()) {
                try (var transaction = Transaction.openRoot()) {
                    int accepted = hotbar.storage().insert(ItemResource.of(extra), extra.getCount(), transaction);
                    transaction.commit();
                    extra.shrink(accepted);
                }
            }
            if (!extra.isEmpty()) Block.popResource(world, pos, extra);
        }
        if (!hotbar.isRemoved()) hotbar.sync();
    }

    private static final class Actor extends FakePlayer {
        private Actor(ServerLevel world) { super(world, PROFILE); }
        @Override public float getAttackStrengthScale(float partialTick) { return 1f; }
    }
}
