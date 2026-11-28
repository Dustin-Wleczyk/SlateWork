package org.sophia.slate_work.client.lens;

import at.petrak.hexcasting.api.client.ScryingLensOverlayRegistry;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import org.sophia.slate_work.blocks.entities.MacroLociEntity;
import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.StorageLocusEntity;
import org.sophia.slate_work.blocks.DreamerLoci;
import org.sophia.slate_work.blocks.SaveLoci;
import org.sophia.slate_work.blocks.entities.SaveLociEntity;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.common.lib.hex.HexImageComponents;
import org.sophia.slate_work.blocks.entities.BroadcasterLociEntity;
import org.sophia.slate_work.blocks.entities.TradeLociEntity;
import org.sophia.slate_work.blocks.entities.SentinelLociEntity;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;

@EventBusSubscriber(modid = SlateWork.MOD_ID, value = Dist.CLIENT)
public final class LocusOverlays {
    private LocusOverlays() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(LocusOverlays::register);
    }

    public static void register() {
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.DREAMER.get(), (lines, state, pos, observer, world, face) -> {
            lines.add(Pair.of(new ItemStack(Items.ENDER_PEARL), Component.translatable("slate_work.scrying.fake_player")
                .append(dreamerFlag(state.getValue(DreamerLoci.VECTOR)))));
            lines.add(Pair.of(new ItemStack(Items.DIAMOND_SWORD), Component.translatable("slate_work.scrying.fake_player.2")
                .append(dreamerFlag(!state.getValue(DreamerLoci.USE_ITEM)))));
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.MAINFRAME.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(SaveLoci.base(state, pos)) instanceof SaveLociEntity mainframe) {
                var data = mainframe.saved();
                var stack = Component.empty();
                for (var iota : data.getStack()) stack.append(iota.display()).append(" ");
                var escaped = Component.empty();
                for (var iota : data.getParenthesized()) escaped.append(iota.getIota().display()).append(" ");
                var ravenmind = data.getComponent(HexImageComponents.RAVENMIND.get());
                lines.add(saveLine("stack", stack));
                lines.add(saveLine("ravenmind", (ravenmind == null ? new NullIota() : ravenmind).display()));
                lines.add(saveLine("ops", Component.literal(Long.toString(data.getOpsConsumed()))));
                lines.add(saveLine("escaping", Component.translatable(
                    data.getEscapeNext() ? "hexcasting.tooltip.boolean_true" : "hexcasting.tooltip.boolean_false")));
                lines.add(saveLine("escaped", escaped));
                lines.add(saveLine("paren", Component.literal(Integer.toString(data.getParenCount()))));
            }
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.MACRO.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(pos) instanceof MacroLociEntity macro) {
                var drawing = new PatternIota(macro.getPattern()).display();
                lines.add(Pair.of(ItemStack.EMPTY, Component.translatable("slate_work.scrying.macro.top")
                    .withStyle(ChatFormatting.GOLD).append(drawing)));
                var contents = macro.contents();
                if (contents != null) lines.add(Pair.of(macro.getFocus(), contents.display()));
            }
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.SENTINEL.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(pos) instanceof SentinelLociEntity cache) {
                lines.add(Pair.of(ItemStack.EMPTY, new Vec3Iota(cache.getSentPos()).display()));
            }
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.BROADCASTER.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(pos) instanceof BroadcasterLociEntity door) {
                lines.add(Pair.of(new ItemStack(Items.SCULK_SHRIEKER), door.getIota().display()));
            }
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.TRADE.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(pos) instanceof TradeLociEntity merchant) {
                var profession = merchant.getVillagerData().profession().value().name();
                lines.add(Pair.of(new ItemStack(Items.VILLAGER_SPAWN_EGG), profession));
                int index = 0;
                for (var offer : merchant.getOffers()) lines.add(offerLine(index++, offer));
            }
        });
        ScryingLensOverlayRegistry.addDisplayer(SlateWork.STORAGE.get(), (lines, state, pos, observer, world, face) -> {
            if (world.getBlockEntity(pos) instanceof StorageLocusEntity vessel) {
                var storage = vessel.storage();
                for (int slot = 0; slot < storage.size(); slot++) {
                    var resource = storage.getResource(slot);
                    if (resource.isEmpty()) continue;
                    var stack = resource.toStack(1);
                    lines.add(Pair.of(stack, stack.getHoverName().copy().append(" x" + storage.getAmountAsLong(slot))));
                }
            }
        });
    }

    private static Component dreamerFlag(boolean enabled) {
        return Component.translatable(enabled ? "hexcasting.tooltip.boolean_true" : "hexcasting.tooltip.boolean_false")
            .withStyle(enabled ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED);
    }

    private static Pair<ItemStack, Component> saveLine(String name, Component value) {
        return Pair.of(ItemStack.EMPTY, Component.translatable("slate_work.scrying.save." + name).append(value));
    }

    private static Pair<ItemStack, Component> offerLine(int index, MerchantOffer offer) {
        var base = offer.getBaseCostA();
        var adjusted = offer.getCostA();
        var second = offer.getCostB();
        var result = offer.getResult();
        var line = Component.empty().append(Component.literal(index + ": ").withStyle(ChatFormatting.GREEN))
            .append(adjusted.getHoverName());
        if (base.getCount() != adjusted.getCount()) {
            line.append(Component.literal(" x" + base.getCount()).withStyle(ChatFormatting.RED, ChatFormatting.STRIKETHROUGH));
        }
        line.append(" x" + adjusted.getCount());
        if (!second.isEmpty()) line.append(" + ").append(second.getHoverName()).append(" x" + second.getCount());
        line.append(" → ").append(result.getHoverName());
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(result);
        for (var enchantment : enchantments.keySet()) {
            line.append(" ").append(Enchantment.getFullname(enchantment, enchantments.getLevel(enchantment)));
        }
        line.append(" x" + result.getCount() + " [")
            .append(Component.literal(offer.getUses() + " / " + offer.getMaxUses()).withStyle(ChatFormatting.AQUA))
            .append("]");
        return Pair.of(result, line);
    }
}
