package org.sophia.slate_work;

import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame;
import at.petrak.hexcasting.api.casting.eval.vm.ImageComponentType;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import org.sophia.slate_work.blocks.MacroLoci;
import org.sophia.slate_work.blocks.entities.MacroLociEntity;
import org.sophia.slate_work.blocks.BlockBreakLoci;
import org.sophia.slate_work.blocks.BlockBreakLociEntity;
import org.sophia.slate_work.casting.actions.CircleReflection;
import org.sophia.slate_work.casting.actions.OpSetMacro;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.entity.EquipmentSlot;
import org.sophia.slate_work.item.AllayPigment;
import org.sophia.slate_work.item.WhisperingStone;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import org.sophia.slate_work.GUI.Ghost3x3ScreenHandler;
import org.sophia.slate_work.GUI.HotbarLociMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import org.sophia.slate_work.blocks.impetus.ListeningChat;
import org.sophia.slate_work.blocks.impetus.ListeningImpetus;
import org.sophia.slate_work.blocks.impetus.ListeningImpetusEntity;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.sophia.slate_work.blocks.AcceleratorLoci;
import org.sophia.slate_work.blocks.AmbitLoci;
import org.sophia.slate_work.blocks.BroadcasterLoci;
import org.sophia.slate_work.blocks.CraftingLoci;
import org.sophia.slate_work.blocks.RedstoneLoci;
import org.sophia.slate_work.blocks.SpeedLoci;
import org.sophia.slate_work.blocks.SaveLoci;
import org.sophia.slate_work.blocks.entities.SaveLociEntity;
import org.sophia.slate_work.blocks.MuteLoci;
import org.sophia.slate_work.blocks.SentinelLoci;
import org.sophia.slate_work.blocks.entities.SentinelLociEntity;
import org.sophia.slate_work.casting.actions.sentinel.OpGetSents;
import org.sophia.slate_work.casting.actions.sentinel.OpSetSents;
import org.sophia.slate_work.blocks.StorageLocus;
import org.sophia.slate_work.blocks.TradeLoci;
import org.sophia.slate_work.blocks.entities.TradeLociEntity;
import org.sophia.slate_work.blocks.entities.BroadcasterLociEntity;
import org.sophia.slate_work.casting.actions.OpReadBroadcast;
import org.sophia.slate_work.casting.actions.trades.OpGetTrades;
import org.sophia.slate_work.casting.actions.trades.OpExchangeMind;
import org.sophia.slate_work.casting.actions.trades.OpInduceRestock;
import org.sophia.slate_work.blocks.entities.CraftingLociEntity;
import org.sophia.slate_work.casting.actions.storage.OpGetCraftingCount;
import org.sophia.slate_work.casting.actions.storage.OpSetCraftingCount;
import org.sophia.slate_work.casting.actions.storage.OpSetCraftingLoci;
import org.sophia.slate_work.blocks.StorageLocusEntity;
import org.sophia.slate_work.blocks.HotbarLoci;
import org.sophia.slate_work.blocks.DreamerLoci;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;
import org.sophia.slate_work.casting.actions.hotbar.OpGetHotbarItems;
import org.sophia.slate_work.casting.actions.hotbar.OpSetHotbarSlot;

import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

@Mod(SlateWork.MOD_ID)
public final class SlateWork {
    public static final String MOD_ID = "slate_work";
    private static final ModConfigSpec STARTUP_CONFIG;
    private static final ModConfigSpec.BooleanValue EDIBLE_REPLICATED_ALLAY;

    static {
        var builder = new ModConfigSpec.Builder();
        EDIBLE_REPLICATED_ALLAY = builder
                .comment("Makes Replicated Allays edible. Requires a restart.")
                .define("imAGummyBear", false);
        STARTUP_CONFIG = builder.build();
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<ImageComponentType<?>> COMPONENTS = DeferredRegister.create(HexRegistries.IMAGE_COMPONENT, MOD_ID);
    private static final DeferredRegister<ContinuationFrame.Type<?>> FRAMES =
            DeferredRegister.create(HexRegistries.CONTINUATION_TYPE, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<Ghost3x3ScreenHandler>> GHOST_3X3_SCREEN =
            MENUS.register("ghost3x3screen", () -> new MenuType<>(Ghost3x3ScreenHandler::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<HotbarLociMenu>> HOTBAR_SCREEN =
            MENUS.register("hotbar_loci_screen", () -> new MenuType<>(HotbarLociMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private static final DeferredRegister<ActionRegistryEntry> ACTIONS = DeferredRegister.create(HexRegistries.ACTION, MOD_ID);

    public static final DeferredBlock<StorageLocus> STORAGE = BLOCKS.registerBlock("storage_loci", StorageLocus::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).pushReaction(PushReaction.POPPED).noLootTable());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageLocusEntity>> STORAGE_ENTITY =
            ENTITIES.register("storage_loci", () -> new BlockEntityType<>(StorageLocusEntity::new, STORAGE.get()));
    public static final DeferredBlock<HotbarLoci> HOTBAR = BLOCKS.registerBlock("hotbar_loci", HotbarLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<DreamerLoci> DREAMER = BLOCKS.registerBlock("fake_player_loci", DreamerLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HotbarLociEntity>> HOTBAR_ENTITY =
            ENTITIES.register("hotbar_loci", () -> new BlockEntityType<>(HotbarLociEntity::new, HOTBAR.get()));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<BlockPos>> HOTBAR_BINDING =
            COMPONENTS.register("hotbar_loci", () -> new ImageComponentType<>(BlockPos.CODEC, BlockPos.STREAM_CODEC, false));
    public static final DeferredBlock<RedstoneLoci> REDSTONE = BLOCKS.registerBlock("redstone_loci", RedstoneLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<AcceleratorLoci> ACCELERATOR = BLOCKS.registerBlock("accelerator_loci", AcceleratorLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<AmbitLoci> AMBIT = BLOCKS.registerBlock("ambit_loci", AmbitLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<AmbitLoci.Extension>> AMBIT_EXTENSION =
            COMPONENTS.register("ambit_loci", () -> new ImageComponentType<>(
                    AmbitLoci.Extension.CODEC, AmbitLoci.Extension.STREAM_CODEC, false));
    public static final DeferredBlock<SentinelLoci> SENTINEL = BLOCKS.registerBlock("sentinel_loci", SentinelLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SentinelLociEntity>> SENTINEL_ENTITY =
            ENTITIES.register("sentinel_loci", () -> new BlockEntityType<>(SentinelLociEntity::new, SENTINEL.get()));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<List<BlockPos>>> SENTINEL_LOCI =
            COMPONENTS.register("sentinel_loci", () -> new ImageComponentType<>(
                    BlockPos.CODEC.listOf(), BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), false));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Long>> SENTINEL_COUNT =
            COMPONENTS.register("sentinel_count", () -> new ImageComponentType<>(
                    Codec.LONG, ByteBufCodecs.VAR_LONG, false));
    public static final DeferredBlock<MuteLoci> MUFFLING = BLOCKS.registerBlock("mute_loci", MuteLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Double>> CIRCLE_VOLUME =
            COMPONENTS.register("mute_loci", () -> new ImageComponentType<>(
                    Codec.doubleRange(0, 1), ByteBufCodecs.DOUBLE, false));
    public static final DeferredBlock<SaveLoci> MAINFRAME = BLOCKS.registerBlock("save_loci", SaveLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SaveLociEntity>> MAINFRAME_ENTITY =
            ENTITIES.register("save_loci", () -> new BlockEntityType<>(SaveLociEntity::new, MAINFRAME.get()));
    public static final DeferredBlock<Block> SLATE_PLATED_PLANKS = decorativeSlate("slate_plated_edified_planks");
    public static final DeferredBlock<Block> COPPER_PLATED_SLATE = decorativeSlate("copper_plated_slate");
    public static final DeferredBlock<Block> AMETHYST_SLATE = decorativeSlate("amethyst_embedded_slate");
    public static final DeferredBlock<Block> REPLICATED_ALLAY = BLOCKS.registerBlock("replicated_allay", Block::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).sound(SoundType.AMETHYST).strength(0, 0));
    public static final DeferredHolder<Item, AllayPigment> ALLAY_PIGMENT =
            ITEMS.registerItem("allay_pigment", AllayPigment::new, properties -> properties.stacksTo(1));
    public static final DeferredBlock<BlockBreakLoci> EXTRACTOR = BLOCKS.registerBlock("block_break_loci", BlockBreakLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).pushReaction(PushReaction.POPPED)
                    .overrideLootTable(java.util.Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                            Identifier.fromNamespaceAndPath(MOD_ID, "blocks/block_break_loci")))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockBreakLociEntity>> EXTRACTOR_ENTITY =
            ENTITIES.register("block_break_loci", () -> new BlockEntityType<>(BlockBreakLociEntity::new, EXTRACTOR.get()));
    public static final DeferredBlock<SpeedLoci> REGULATOR = BLOCKS.registerBlock("speed_loci", SpeedLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<BroadcasterLoci> BROADCASTER = BLOCKS.registerBlock("broadcaster_loci", BroadcasterLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BroadcasterLociEntity>> BROADCASTER_ENTITY =
            ENTITIES.register("broadcaster_loci", () -> new BlockEntityType<>(BroadcasterLociEntity::new, BROADCASTER.get()));
    private static final DeferredRegister<DataComponentType<?>> ITEM_DATA = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WhisperingStone.Binding>> WHISPER_BINDING =
            ITEM_DATA.register("whispering_stone_component", () -> DataComponentType.<WhisperingStone.Binding>builder()
                .persistent(WhisperingStone.Binding.CODEC).networkSynchronized(WhisperingStone.Binding.STREAM_CODEC).build());
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Boolean>> WHISPER_EXTENDED =
            COMPONENTS.register("whispering_extended", () -> new ImageComponentType<>(Codec.BOOL, ByteBufCodecs.BOOL, false));
    public static final DeferredHolder<Item, WhisperingStone> WHISPERING = ITEMS.registerItem("whispering_stone", WhisperingStone::new,
            props -> props.stacksTo(1).component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST)
                .setDamageOnHurt(false).build()));
    public static final DeferredHolder<Item, WhisperingStone> HEXTENDED = ITEMS.registerItem("whispering_hextended_stone", WhisperingStone::new,
            props -> props.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST)
                .setDamageOnHurt(false).build()));
    public static final DeferredBlock<ListeningImpetus> LISTENING = BLOCKS.registerBlock("listening_impetus", ListeningImpetus::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.IMPETUS_EMPTY.get()).pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ListeningImpetusEntity>> LISTENING_ENTITY =
            ENTITIES.register("listening_impetus", () -> new BlockEntityType<>(ListeningImpetusEntity::new, LISTENING.get()));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<UUID>> LISTENING_SPEAKER =
            COMPONENTS.register("listening_impetus", () -> new ImageComponentType<>(UUIDUtil.CODEC, UUIDUtil.STREAM_CODEC, false));
    public static final DeferredBlock<MacroLoci> MACRO = BLOCKS.registerBlock("macro_loci", MacroLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MacroLociEntity>> MACRO_ENTITY =
            ENTITIES.register("macro_loci", () -> new BlockEntityType<>(MacroLociEntity::new, MACRO.get()));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Map<String, Iota>>> MACROS =
            COMPONENTS.register("macro_loci", () -> new ImageComponentType<>(
                    Codec.unboundedMap(Codec.STRING, IotaType.TYPED_CODEC),
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, IotaType.TYPED_STREAM_CODEC), false));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Integer>> ACCELERATION =
            COMPONENTS.register("accelerator_loci", () -> new ImageComponentType<>(
                    Codec.intRange(0, Integer.MAX_VALUE), ByteBufCodecs.VAR_INT, false));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<Integer>> CIRCLE_DELAY =
            COMPONENTS.register("speed_loci", () -> new ImageComponentType<>(
                    Codec.intRange(-1, Integer.MAX_VALUE), ByteBufCodecs.VAR_INT, false));
    public static final DeferredBlock<CraftingLoci> CRAFTING = BLOCKS.registerBlock("crafting_loci", CraftingLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraftingLociEntity>> CRAFTING_ENTITY =
            ENTITIES.register("crafting_loci", () -> new BlockEntityType<>(CraftingLociEntity::new, CRAFTING.get()));
    public static final DeferredBlock<TradeLoci> TRADE = BLOCKS.registerBlock("trade_loci", TradeLoci::new,
            () -> BlockBehaviour.Properties.ofFullCopy(HexBlocks.SLATE.get()).pushReaction(PushReaction.POPPED).noLootTable());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradeLociEntity>> TRADE_ENTITY =
            ENTITIES.register("trade_loci", () -> new BlockEntityType<>(TradeLociEntity::new, TRADE.get()));
    public static final DeferredHolder<ImageComponentType<?>, ImageComponentType<List<BlockPos>>> LOCI =
            COMPONENTS.register("storage_loci", () -> new ImageComponentType<>(
                    BlockPos.CODEC.listOf(), BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), false));

    static {
        ITEMS.registerSimpleBlockItem(STORAGE);
        ITEMS.registerSimpleBlockItem(HOTBAR);
        ITEMS.registerSimpleBlockItem(DREAMER);
        ACTIONS.register("wave_position", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqdaadqaeeaa", HexDir.SOUTH_WEST), CircleReflection.POSITION));
        ACTIONS.register("wave_normal", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqdaadqaeewa", HexDir.SOUTH_WEST), CircleReflection.NORMAL));
        ACTIONS.register("wave_speed", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqdaadqaeewq", HexDir.SOUTH_WEST), CircleReflection.SPEED));
        ACTIONS.register("media_reflection", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqdaadqae", HexDir.SOUTH_WEST), CircleReflection.MEDIA));
        ACTIONS.register("set_slot", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqawawa", HexDir.SOUTH_WEST), OpSetHotbarSlot.INSTANCE));
        ACTIONS.register("get_items", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqawawaedd", HexDir.SOUTH_WEST), OpGetHotbarItems.INSTANCE));
        ITEMS.registerSimpleBlockItem(REDSTONE);
        ITEMS.registerSimpleBlockItem(ACCELERATOR);
        ITEMS.registerSimpleBlockItem(AMBIT, props -> props.rarity(Rarity.UNCOMMON));
        ITEMS.registerSimpleBlockItem(SENTINEL, props -> props.rarity(Rarity.UNCOMMON));
        ACTIONS.register("set_sents", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("waeawaewawwa", HexDir.EAST), OpSetSents.INSTANCE));
        ACTIONS.register("get_sents", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("waeawaewawwaeq", HexDir.EAST), OpGetSents.INSTANCE));
        ITEMS.registerSimpleBlockItem(REGULATOR);
        ITEMS.registerSimpleBlockItem(SLATE_PLATED_PLANKS);
        ITEMS.registerSimpleBlockItem(COPPER_PLATED_SLATE);
        ITEMS.registerSimpleBlockItem(AMETHYST_SLATE);
        ITEMS.registerSimpleBlockItem(REPLICATED_ALLAY, properties -> {
            if (EDIBLE_REPLICATED_ALLAY.get()) {
                properties.food(new FoodProperties.Builder().nutrition(1).saturationModifier(1f).alwaysEdible().build(),
                        Consumables.defaultFood().consumeSeconds(0.8f).build());
            }
            return properties;
        });
        ITEMS.registerSimpleBlockItem(EXTRACTOR, props -> props.component(DataComponents.ENCHANTABLE, new Enchantable(15)));
        ITEMS.registerSimpleBlockItem(MAINFRAME, props -> props.rarity(Rarity.UNCOMMON));
        ITEMS.registerSimpleBlockItem(MUFFLING, props -> props.rarity(Rarity.UNCOMMON));
        ITEMS.registerSimpleBlockItem(BROADCASTER);
        ITEMS.registerSimpleBlockItem(MACRO);
        ITEMS.registerSimpleBlockItem(LISTENING);
        ACTIONS.register("set_macro", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("qqqwqqqqqaqeeaqwqae", HexDir.WEST), OpSetMacro.INSTANCE));
        ACTIONS.register("read_broadcast", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("aqwqaweeeeewwaaw", HexDir.WEST), OpReadBroadcast.INSTANCE));
        ITEMS.registerSimpleBlockItem(CRAFTING);
        ITEMS.registerSimpleBlockItem(TRADE);
        ACTIONS.register("get_trades", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaewedeadwdwd", HexDir.SOUTH_WEST), OpGetTrades.INSTANCE));
        ACTIONS.register("exchange_mind", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqawawaddwwdqeeqdwwd", HexDir.SOUTH_WEST), OpExchangeMind.INSTANCE));
        ACTIONS.register("induce_restock", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwaeaeqqeaeawedaawqwawqa", HexDir.SOUTH_WEST), OpInduceRestock.INSTANCE));
        ACTIONS.register("set_craft", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwaeadawwadaeaw", HexDir.SOUTH_WEST), OpSetCraftingLoci.INSTANCE));
        ACTIONS.register("get_craft_count", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwaeadawwadaeawdaa", HexDir.SOUTH_WEST), OpGetCraftingCount.INSTANCE));
        ACTIONS.register("set_craft_count", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwaeadawwadaeawedd", HexDir.SOUTH_WEST), OpSetCraftingCount.INSTANCE));
        FRAMES.register("get_items", () -> GetItemsFrame.TYPE);
        ACTIONS.register("get_item", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwqqwqwwqwqqweqwaweadwawwwawdaewawq", HexDir.SOUTH_WEST), GetItems.INSTANCE));
        FRAMES.register("check_items", () -> CheckItemsFrame.TYPE);
        ACTIONS.register("check_item", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqqddqeeqddq", HexDir.SOUTH_WEST), CheckItems.INSTANCE));
        ACTIONS.register("sort_items", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqqwaeadaeawq", HexDir.SOUTH_WEST), SortItems.INSTANCE));
        ACTIONS.register("store_item", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqwaeaeqqeaeaw", HexDir.SOUTH_WEST), StoreItem.INSTANCE));
        ACTIONS.register("get_storage", () -> new ActionRegistryEntry(
                HexPattern.fromAngleString("eaqwqaeqqdeewweedq", HexDir.SOUTH_WEST), (env, image, continuation) -> {
                    if (!(env instanceof CircleCastEnv)) throw new MishapNoSpellCircle();
                    List<BlockPos> loci = image.getComponent(LOCI.get());
                    List<Iota> positions = loci == null ? List.of() :
                            loci.stream().<Iota>map(pos -> new Vec3Iota(Vec3.atCenterOf(pos))).toList();
                    var result = image.copy(image.getStack().appended(new ListIota(positions)), image.getParenCount(),
                            image.getParenthesized(), image.getEscapeNext(), image.getSimulateNext(),
                            image.getOpsConsumed() + 1, image.getComponents());
                    return new OperationResult(result,
                            List.of(), continuation, HexEvalSounds.NORMAL_EXECUTE.get());
                }));
    }

    private static DeferredBlock<Block> decorativeSlate(String id) {
        return BLOCKS.registerBlock(id, Block::new,
                () -> BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)
                        .overrideLootTable(java.util.Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                                Identifier.fromNamespaceAndPath(MOD_ID, "blocks/" + id)))));
    }

    public SlateWork(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.STARTUP, STARTUP_CONFIG);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        COMPONENTS.register(bus);
        FRAMES.register(bus);
        ACTIONS.register(bus);
        MENUS.register(bus);
        ITEM_DATA.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ListeningChat::onChat);
        CastingEnvironment.addCreateEventListener((environment, image) -> {
            if (environment instanceof CircleCastEnv circle) {
                circle.addExtension(new AmbitLoci.Range(circle));
                circle.addExtension(new SentinelLoci.Range(circle));
                circle.addExtension(new HotbarCasting(circle));
                if (circle.getImpetus() instanceof ListeningImpetusEntity) {
                    circle.addExtension(new ListeningChat.Ambit(circle));
                }
            }
        });
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.Item.BLOCK, STORAGE_ENTITY.get(), (entity, side) -> entity.storage());
            event.registerBlockEntity(Capabilities.Item.BLOCK, HOTBAR_ENTITY.get(), (entity, side) -> entity.storage());
        });
    }
}
