package com.fulloran.roadsidemarket.economy;

import com.fulloran.roadsidemarket.registry.ModBlocks;
import com.fulloran.roadsidemarket.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class MarketCatalog {
    private static final List<MarketOffer> OFFERS = new ArrayList<>();

    private static final Set<String> EXCLUDE_EXACT = Set.of(
            "air", "barrier", "bedrock", "light", "end_portal_frame", "knowledge_book", "debug_stick",
            "spawner", "trial_spawner", "vault", "reinforced_deepslate", "structure_block", "structure_void",
            "jigsaw", "test_block", "test_instance_block"
    );

    private static final Set<String> PRODUCE_EXACT = Set.of(
            "sugar_cane", "cactus", "bamboo", "kelp", "seagrass", "short_grass", "tall_grass", "fern",
            "large_fern", "vine", "wheat", "bone_meal", "dead_bush", "bush", "firefly_bush", "red_shrub",
            "lily_pad", "brown_mushroom", "red_mushroom", "crimson_fungus", "warped_fungus", "nether_wart",
            "cocoa_beans", "pumpkin", "melon", "chorus_flower", "dried_kelp", "egg", "brown_egg", "blue_egg",
            "turtle_egg", "azalea", "flowering_azalea", "big_dripleaf", "small_dripleaf", "torchflower",
            "pitcher_plant", "pitcher_pod", "pink_petals", "wildflowers", "dandelion", "golden_dandelion",
            "poppy", "allium", "azure_bluet", "oxeye_daisy", "cornflower", "lily_of_the_valley", "blue_orchid",
            "wither_rose", "sunflower", "lilac", "rose_bush", "peony", "closed_eyeblossom", "open_eyeblossom",
            "spore_blossom", "cactus_flower", "leaf_litter", "beetroot", "carrot", "potato", "poisonous_potato",
            "short_dry_grass", "tall_dry_grass", "pale_hanging_moss", "hanging_roots", "mangrove_propagule",
            "crimson_roots", "warped_roots", "nether_sprouts", "twisting_vines", "weeping_vines", "cake"
    );

    private static final Set<String> RARE_AUTO = Set.of(
            "conduit", "end_crystal", "heart_of_the_sea", "heavy_core", "shulker_shell", "dragon_breath",
            "sniffer_egg", "dragon_egg", "echo_shard", "beacon", "elytra", "enchanted_golden_apple", "ender_eye",
            "ender_pearl", "ghast_tear", "goat_horn", "mace", "nether_star", "respawn_anchor", "totem_of_undying",
            "trident"
    );

    private static final Set<String> MINING_EXACT = Set.of(
            "coal", "charcoal", "coal_block", "iron_block", "gold_block", "diamond_block", "emerald_block",
            "lapis_block", "copper_block", "netherite_block", "raw_iron", "raw_copper", "raw_gold",
            "raw_iron_block", "raw_copper_block", "raw_gold_block", "diamond", "emerald", "lapis_lazuli",
            "quartz", "amethyst_shard", "glowstone_dust", "obsidian", "crying_obsidian", "ancient_debris",
            "netherite_scrap", "flint", "clay_ball", "prismarine_shard", "prismarine_crystals", "sulfur",
            "cinnabar", "potent_sulfur"
    );

    private static final Set<String> TOOL_EXACT = Set.of(
            "bucket", "bow", "crossbow", "arrow", "spectral_arrow", "tipped_arrow", "shield", "shears",
            "flint_and_steel", "fishing_rod", "carrot_on_a_stick", "warped_fungus_on_a_stick", "brush",
            "spyglass", "compass", "recovery_compass", "clock", "lead", "name_tag", "saddle", "wolf_armor"
    );

    private static final Set<String> MISC_EXACT = Set.of(
            "potion", "splash_potion", "lingering_potion", "brewing_stand", "cauldron", "glass_bottle",
            "blaze_powder", "magma_cream", "glistering_melon_slice", "fermented_spider_eye", "rabbit_foot",
            "phantom_membrane", "experience_bottle", "enchanting_table", "stick", "bowl", "string", "feather",
            "leather", "rabbit_hide", "armadillo_scute", "turtle_scute", "paper", "book", "writable_book",
            "written_book", "map", "filled_map", "fire_charge", "wind_charge", "snowball", "slime_ball",
            "honeycomb", "resin_clump", "nautilus_shell", "breeze_rod", "disc_fragment_5", "firework_rocket",
            "firework_star", "ominous_bottle", "trial_key", "ominous_trial_key", "ender_chest", "sugar", "bone",
            "ink_sac", "glow_ink_sac", "blaze_rod", "bundle", "gunpowder"
    );

    private static final Set<String> BUILDING_MATERIAL_ITEMS = Set.of(
            "brick", "nether_brick", "resin_brick", "armor_stand", "item_frame", "glow_item_frame", "painting"
    );

    static {
        registeredCurated();

        Set<Item> existing = new HashSet<>();
        for (MarketOffer offer : OFFERS) {
            existing.add(offer.item());
        }
        TreeMap<String, Item> remaining = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (existing.contains(item)) {
                continue;
            }
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (!"minecraft".equals(key.getNamespace())) {
                continue;
            }
            String path = key.getPath();
            if (isExcludedVanilla(path)) {
                continue;
            }
            remaining.put(path, item);
        }
        for (var entry : remaining.entrySet()) {
            String path = entry.getKey();
            Item item = entry.getValue();
            MarketCategory cat = classifyVanilla(path, item);
            int price = autoPrice(path, item, cat);
            int count = autoCount(item, price);
            boolean rare = cat == MarketCategory.RARE_ITEMS;
            reg("vanilla_" + path, item, count, cat, price, 0, 0, true, rare);
        }
        registeredModded(existing);
    }

    /** Auto-registers goods from every other installed mod, so modded items show up in the catalog. */
    private static void registeredModded(Set<Item> existing) {
        if (!com.fulloran.roadsidemarket.RoadsideMarketConfig.includeModdedItems) {
            return;
        }
        TreeMap<String, Item> modded = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (!existing.add(item)) {
                continue;
            }
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if ("minecraft".equals(key.getNamespace()) || "roadside_market".equals(key.getNamespace())) {
                continue;
            }
            if (com.fulloran.roadsidemarket.RoadsideMarketConfig.excludedModNamespaces.contains(key.getNamespace())) {
                continue;
            }
            if (item instanceof SpawnEggItem || isExcludedModded(key.getPath())) {
                continue;
            }
            modded.put(key.toString(), item);
        }
        for (var entry : modded.entrySet()) {
            Identifier key = Identifier.parse(entry.getKey());
            Item item = entry.getValue();
            String path = key.getPath();
            MarketCategory cat = classifyModded(path, item);
            int price = moddedPrice(path, item, cat);
            int count = autoCount(item, price);
            reg("mod_" + key.getNamespace() + "_" + path, item, count, cat, price, 0, 0, true,
                    cat == MarketCategory.RARE_ITEMS);
        }
    }

    private static boolean isExcludedModded(String path) {
        return path.contains("spawn_egg") || path.contains("debug") || path.contains("command_block")
                || path.startsWith("test_") || path.contains("dummy") || path.contains("placeholder");
    }

    private static MarketCategory classifyModded(String path, Item item) {
        Rarity rarity = new ItemStack(item).getRarity();
        if (rarity == Rarity.EPIC || rarity == Rarity.RARE) {
            return MarketCategory.RARE_ITEMS;
        }
        if (item.components().has(DataComponents.FOOD) || item.components().has(DataComponents.CONSUMABLE)) {
            return MarketCategory.PRODUCE_FARM;
        }
        if (item.components().has(DataComponents.TOOL) || item.components().has(DataComponents.WEAPON)
                || item.components().has(DataComponents.EQUIPPABLE)
                || endsWithAny(path, "_pickaxe", "_axe", "_shovel", "_hoe", "_sword", "_helmet", "_chestplate",
                "_leggings", "_boots")) {
            return MarketCategory.TOOLS_COMBAT;
        }
        if (isRedstone(path)) {
            return MarketCategory.REDSTONE_TECH;
        }
        if (item instanceof BlockItem) {
            return MarketCategory.BUILDING_DECOR;
        }
        if (endsWithAny(path, "_ore", "_ingot", "_nugget", "_shard", "_gem", "_crystal", "_dust")) {
            return MarketCategory.MINING_ORES;
        }
        return MarketCategory.MISC;
    }

    private static int moddedPrice(String path, Item item, MarketCategory cat) {
        ItemStack stack = new ItemStack(item);
        Rarity rarity = stack.getRarity();
        int maxStack = stack.getMaxStackSize();
        int base = switch (cat) {
            case PRODUCE_FARM -> 6;
            case BUILDING_DECOR -> 10;
            case MINING_ORES -> 16;
            case TOOLS_COMBAT -> 24;
            case REDSTONE_TECH -> 18;
            case RARE_ITEMS -> 65;
            default -> 14;
        };
        if (stack.isDamageableItem()) {
            base = Math.max(base, 28);
        }
        if (maxStack <= 1) {
            base = Math.max(base, 36);
        } else if (item instanceof BlockItem && maxStack <= 16) {
            base = Math.max(base, 22);
        }
        if (path.contains("netherite")) base = Math.max(base, 90);
        if (path.contains("diamond") || path.contains("emerald")) base = Math.max(base, 55);
        if (path.contains("warp") || path.contains("waystone") || path.contains("teleport")) base = Math.max(base, 48);
        if (path.contains("backpack")) base = Math.max(base, 60);
        if (path.contains("shard") || path.contains("gem") || path.contains("crystal")) base = Math.max(base, 24);
        if (path.contains("enchanted") || path.contains("spellbook")) base = Math.max(base, 70);
        if (rarity == Rarity.UNCOMMON) base = (int) Math.round(base * 1.35);
        if (rarity == Rarity.RARE) base = (int) Math.round(base * 1.8);
        if (rarity == Rarity.EPIC) base = (int) Math.round(base * 2.5);
        return Math.max(2, Math.min(320, base));
    }

    /** Items from other mods for the in-shop display wall, spread round-robin across installed mods. */
    public static List<Item> getModdedShowcaseItems(int limit) {
        Map<String, List<Item>> byMod = new TreeMap<>();
        for (MarketOffer offer : OFFERS) {
            if (!offer.isModded() || offer.baseBuyPrice() <= 0) {
                continue;
            }
            String namespace = BuiltInRegistries.ITEM.getKey(offer.item()).getNamespace();
            byMod.computeIfAbsent(namespace, n -> new ArrayList<>()).add(offer.item());
        }
        List<Item> result = new ArrayList<>();
        int round = 0;
        boolean added = true;
        while (added && result.size() < limit) {
            added = false;
            for (List<Item> items : byMod.values()) {
                if (round < items.size() && result.size() < limit) {
                    result.add(items.get(round));
                    added = true;
                }
            }
            round++;
        }
        return result;
    }

    private static boolean isExcludedVanilla(String path) {
        if (EXCLUDE_EXACT.contains(path)) {
            return true;
        }
        if (path.contains("spawn_egg") || path.contains("command_block")) {
            return true;
        }
        return path.startsWith("infested_");
    }

    private static void registeredCurated() {
        // --- Produce & Farming (unlimited basic survival supplies) ---
        reg("bread", Items.BREAD, 4, MarketCategory.PRODUCE_FARM, 4, 1, 0, true, false);
        reg("cooked_beef", Items.COOKED_BEEF, 4, MarketCategory.PRODUCE_FARM, 8, 2, 0, true, false);
        reg("apple", Items.APPLE, 4, MarketCategory.PRODUCE_FARM, 5, 1, 0, true, false);
        reg("golden_carrot", Items.GOLDEN_CARROT, 4, MarketCategory.PRODUCE_FARM, 14, 0, 0, true, false);
        reg("sweet_berries", Items.SWEET_BERRIES, 8, MarketCategory.PRODUCE_FARM, 4, 1, 0, true, false);
        reg("market_coffee", ModItems.MARKET_COFFEE, 1, MarketCategory.PRODUCE_FARM, 6, 0, 0, true, false);
        reg("market_soda", ModItems.MARKET_SODA, 1, MarketCategory.PRODUCE_FARM, 5, 0, 0, true, false);
        reg("wheat_seeds", Items.WHEAT_SEEDS, 16, MarketCategory.PRODUCE_FARM, 3, 0, 0, true, false);
        reg("carrot", Items.CARROT, 8, MarketCategory.PRODUCE_FARM, 4, 2, 0, true, false);
        reg("potato", Items.POTATO, 8, MarketCategory.PRODUCE_FARM, 4, 2, 0, true, false);
        reg("pumpkin_seeds", Items.PUMPKIN_SEEDS, 4, MarketCategory.PRODUCE_FARM, 5, 0, 0, true, false);
        reg("melon_seeds", Items.MELON_SEEDS, 4, MarketCategory.PRODUCE_FARM, 5, 0, 0, true, false);
        reg("sugar_cane", Items.SUGAR_CANE, 8, MarketCategory.PRODUCE_FARM, 6, 2, 0, true, false);
        reg("bone_meal", Items.BONE_MEAL, 16, MarketCategory.PRODUCE_FARM, 6, 0, 0, true, false);
        reg("oak_sapling", Items.OAK_SAPLING, 4, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("spruce_sapling", Items.SPRUCE_SAPLING, 4, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("birch_sapling", Items.BIRCH_SAPLING, 8, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("jungle_sapling", Items.JUNGLE_SAPLING, 8, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("acacia_sapling", Items.ACACIA_SAPLING, 8, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("dark_oak_sapling", Items.DARK_OAK_SAPLING, 8, MarketCategory.PRODUCE_FARM, 4, 0, 0, true, false);
        reg("cherry_sapling", Items.CHERRY_SAPLING, 8, MarketCategory.PRODUCE_FARM, 5, 0, 0, true, false);
        reg("honey_bottle", Items.HONEY_BOTTLE, 2, MarketCategory.PRODUCE_FARM, 7, 0, 0, true, false);
        reg("melon", Items.MELON, 8, MarketCategory.PRODUCE_FARM, 6, 2, 0, true, false);
        reg("pumpkin", Items.PUMPKIN, 8, MarketCategory.PRODUCE_FARM, 6, 2, 0, true, false);
        reg("nether_wart", Items.NETHER_WART, 8, MarketCategory.PRODUCE_FARM, 9, 3, 0, true, false);
        reg("golden_apple", Items.GOLDEN_APPLE, 2, MarketCategory.PRODUCE_FARM, 28, 0, 1, true, true);

        // --- Building & Decor (anti-grind unlimited bulk materials) ---
        reg("oak_planks", Items.OAK_PLANKS, 32, MarketCategory.BUILDING_DECOR, 6, 0, 0, true, false);
        reg("spruce_planks", Items.SPRUCE_PLANKS, 32, MarketCategory.BUILDING_DECOR, 6, 0, 0, true, false);
        reg("glass", Items.GLASS, 32, MarketCategory.BUILDING_DECOR, 8, 0, 0, true, false);
        reg("bricks", Items.BRICKS, 32, MarketCategory.BUILDING_DECOR, 10, 0, 0, true, false);
        reg("stone_bricks", Items.STONE_BRICKS, 32, MarketCategory.BUILDING_DECOR, 7, 0, 0, true, false);
        reg("terracotta", Items.TERRACOTTA, 32, MarketCategory.BUILDING_DECOR, 9, 0, 0, true, false);
        reg("quartz_block", Items.QUARTZ_BLOCK, 16, MarketCategory.BUILDING_DECOR, 14, 0, 0, true, false);
        reg("torch", Items.TORCH, 32, MarketCategory.BUILDING_DECOR, 5, 0, 0, true, false);
        reg("lantern", Items.LANTERN, 8, MarketCategory.BUILDING_DECOR, 10, 0, 0, true, false);
        reg("glowstone", Items.GLOWSTONE, 8, MarketCategory.BUILDING_DECOR, 12, 0, 0, true, false);
        reg("scaffolding", Items.SCAFFOLDING, 16, MarketCategory.BUILDING_DECOR, 8, 0, 0, true, false);
        reg("bell", Items.BELL, 1, MarketCategory.BUILDING_DECOR, 36, 0, 1, true, false);
        reg("delivery_mailbox", ModBlocks.DELIVERY_MAILBOX.asItem(), 1, MarketCategory.BUILDING_DECOR, 18, 0, 0, true, false);
        reg("market_display_counter", ModBlocks.MARKET_DISPLAY_COUNTER.asItem(), 1, MarketCategory.BUILDING_DECOR, 12, 0, 0, true, false);

        // --- Mining & Ores ---
        reg("coal", Items.COAL, 16, MarketCategory.MINING_ORES, 12, 7, 0, true, false);
        reg("lapis_lazuli", Items.LAPIS_LAZULI, 16, MarketCategory.MINING_ORES, 14, 5, 0, true, false);
        reg("copper_ingot", Items.COPPER_INGOT, 8, MarketCategory.MINING_ORES, 12, 7, 0, true, false);
        reg("iron_ingot", Items.IRON_INGOT, 4, MarketCategory.MINING_ORES, 16, 10, 0, true, false);
        reg("gold_ingot", Items.GOLD_INGOT, 4, MarketCategory.MINING_ORES, 22, 13, 0, true, false);
        reg("amethyst_shard", Items.AMETHYST_SHARD, 8, MarketCategory.MINING_ORES, 14, 4, 0, true, false);
        reg("obsidian", Items.OBSIDIAN, 4, MarketCategory.MINING_ORES, 20, 0, 0, true, false);
        reg("diamond", Items.DIAMOND, 1, MarketCategory.MINING_ORES, 64, 40, 2, true, true);
        reg("netherite_scrap", Items.NETHERITE_SCRAP, 1, MarketCategory.MINING_ORES, 120, 0, 3, true, true);
        reg("raw_iron", Items.RAW_IRON, 16, MarketCategory.MINING_ORES, 18, 11, 0, true, false);
        reg("raw_copper", Items.RAW_COPPER, 16, MarketCategory.MINING_ORES, 13, 6, 0, true, false);
        reg("raw_gold", Items.RAW_GOLD, 8, MarketCategory.MINING_ORES, 24, 15, 0, true, false);
        reg("charcoal", Items.CHARCOAL, 16, MarketCategory.MINING_ORES, 10, 6, 0, true, false);
        reg("quartz", Items.QUARTZ, 16, MarketCategory.MINING_ORES, 12, 5, 0, true, false);
        reg("glowstone_dust", Items.GLOWSTONE_DUST, 16, MarketCategory.MINING_ORES, 10, 4, 0, true, false);
        reg("emerald", Items.EMERALD, 4, MarketCategory.MINING_ORES, 30, 18, 1, true, true);
        reg("ancient_debris", Items.ANCIENT_DEBRIS, 1, MarketCategory.MINING_ORES, 160, 0, 4, true, true);
        reg("netherite_ingot", Items.NETHERITE_INGOT, 1, MarketCategory.MINING_ORES, 260, 0, 6, true, true);

        // --- Tools & Combat ---
        reg("iron_pickaxe", Items.IRON_PICKAXE, 1, MarketCategory.TOOLS_COMBAT, 18, 0, 0, true, false);
        reg("iron_axe", Items.IRON_AXE, 1, MarketCategory.TOOLS_COMBAT, 18, 0, 0, true, false);
        reg("shield", Items.SHIELD, 1, MarketCategory.TOOLS_COMBAT, 14, 0, 0, true, false);
        reg("spyglass", Items.SPYGLASS, 1, MarketCategory.TOOLS_COMBAT, 16, 0, 0, true, false);
        reg("name_tag", Items.NAME_TAG, 1, MarketCategory.TOOLS_COMBAT, 24, 0, 0, true, false);
        reg("saddle", Items.SADDLE, 1, MarketCategory.TOOLS_COMBAT, 28, 0, 0, true, false);
        reg("bucket", Items.BUCKET, 2, MarketCategory.TOOLS_COMBAT, 22, 0, 0, true, false);
        reg("shears", Items.SHEARS, 2, MarketCategory.TOOLS_COMBAT, 18, 0, 0, true, false);
        reg("flint_and_steel", Items.FLINT_AND_STEEL, 2, MarketCategory.TOOLS_COMBAT, 20, 0, 0, true, false);
        reg("fishing_rod", Items.FISHING_ROD, 2, MarketCategory.TOOLS_COMBAT, 18, 0, 0, true, false);
        reg("diamond_pickaxe", Items.DIAMOND_PICKAXE, 1, MarketCategory.TOOLS_COMBAT, 96, 0, 3, true, true);
        reg("diamond_axe", Items.DIAMOND_AXE, 1, MarketCategory.TOOLS_COMBAT, 96, 0, 3, true, true);
        reg("diamond_shovel", Items.DIAMOND_SHOVEL, 1, MarketCategory.TOOLS_COMBAT, 80, 0, 3, true, true);
        reg("diamond_sword", Items.DIAMOND_SWORD, 1, MarketCategory.TOOLS_COMBAT, 96, 0, 3, true, true);
        reg("diamond_helmet", Items.DIAMOND_HELMET, 1, MarketCategory.TOOLS_COMBAT, 90, 0, 3, true, true);
        reg("diamond_chestplate", Items.DIAMOND_CHESTPLATE, 1, MarketCategory.TOOLS_COMBAT, 120, 0, 4, true, true);
        reg("diamond_leggings", Items.DIAMOND_LEGGINGS, 1, MarketCategory.TOOLS_COMBAT, 105, 0, 4, true, true);
        reg("diamond_boots", Items.DIAMOND_BOOTS, 1, MarketCategory.TOOLS_COMBAT, 85, 0, 3, true, true);

        // --- Redstone & Machinery ---
        reg("redstone", Items.REDSTONE, 16, MarketCategory.REDSTONE_TECH, 12, 4, 0, true, false);
        reg("rail", Items.RAIL, 16, MarketCategory.REDSTONE_TECH, 10, 0, 0, true, false);
        reg("powered_rail", Items.POWERED_RAIL, 6, MarketCategory.REDSTONE_TECH, 18, 0, 0, true, false);
        reg("piston", Items.PISTON, 8, MarketCategory.REDSTONE_TECH, 24, 0, 0, true, false);
        reg("observer", Items.OBSERVER, 4, MarketCategory.REDSTONE_TECH, 30, 0, 0, true, false);
        reg("hopper", Items.HOPPER, 4, MarketCategory.REDSTONE_TECH, 34, 0, 0, true, false);

        // --- Brewing & Misc ---
        reg("blaze_rod", Items.BLAZE_ROD, 8, MarketCategory.MISC, 22, 12, 0, true, false);
        reg("experience_bottle", Items.EXPERIENCE_BOTTLE, 4, MarketCategory.MISC, 20, 0, 0, true, false);
        reg("book", Items.BOOK, 16, MarketCategory.MISC, 10, 0, 0, true, false);
        reg("paper", Items.PAPER, 32, MarketCategory.MISC, 6, 0, 0, true, false);

        // --- Enchanted Books ---
        OFFERS.add(new MarketOffer("mending_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 110, 0, 3, true, true, "ench:mending:1"));
        OFFERS.add(new MarketOffer("unbreaking_3_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 75, 0, 2, true, true, "ench:unbreaking:3"));
        OFFERS.add(new MarketOffer("sharpness_5_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 95, 0, 2, true, true, "ench:sharpness:5"));
        OFFERS.add(new MarketOffer("efficiency_5_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 90, 0, 2, true, true, "ench:efficiency:5"));
        OFFERS.add(new MarketOffer("fortune_3_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 105, 0, 3, true, true, "ench:fortune:3"));
        OFFERS.add(new MarketOffer("silk_touch_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 85, 0, 2, true, true, "ench:silk_touch:1"));
        OFFERS.add(new MarketOffer("protection_4_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 95, 0, 2, true, true, "ench:protection:4"));
        OFFERS.add(new MarketOffer("feather_falling_4_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 70, 0, 2, true, false, "ench:feather_falling:4"));
        OFFERS.add(new MarketOffer("looting_3_book", Items.ENCHANTED_BOOK, 1, MarketCategory.ENCHANTED_BOOKS, 95, 0, 3, true, true, "ench:looting:3"));

        // --- Rarities (expensive + limited stock) ---
        reg("market_credit_card", ModItems.MARKET_CREDIT_CARD, 1, MarketCategory.RARE_ITEMS, 95, 0, 2, true, true);
        reg("ender_pearl", Items.ENDER_PEARL, 2, MarketCategory.RARE_ITEMS, 22, 0, 0, true, false);
        reg("ghast_tear", Items.GHAST_TEAR, 2, MarketCategory.RARE_ITEMS, 64, 0, 3, true, true);
        reg("ender_eye", Items.ENDER_EYE, 2, MarketCategory.RARE_ITEMS, 72, 0, 3, true, true);
        reg("echo_shard", Items.ECHO_SHARD, 1, MarketCategory.RARE_ITEMS, 90, 0, 5, true, true);
        reg("goat_horn", Items.GOAT_HORN, 1, MarketCategory.RARE_ITEMS, 90, 0, 4, true, true);
        reg("respawn_anchor", Items.RESPAWN_ANCHOR, 1, MarketCategory.RARE_ITEMS, 100, 0, 3, true, true);
        reg("villager_spawn_egg", Items.VILLAGER_SPAWN_EGG, 1, MarketCategory.RARE_ITEMS, 140, 0, 4, true, true);
        reg("wither_skull", Items.WITHER_SKELETON_SKULL, 1, MarketCategory.RARE_ITEMS, 140, 0, 5, true, true);
        reg("totem_of_undying", Items.TOTEM_OF_UNDYING, 1, MarketCategory.RARE_ITEMS, 160, 0, 4, true, true);
        reg("enchanted_golden_apple", Items.ENCHANTED_GOLDEN_APPLE, 1, MarketCategory.RARE_ITEMS, 180, 0, 6, true, true);
        reg("mace", Items.MACE, 1, MarketCategory.RARE_ITEMS, 260, 0, 5, true, true);
        reg("trident", Items.TRIDENT, 1, MarketCategory.RARE_ITEMS, 300, 0, 7, true, true);
        reg("elytra", Items.ELYTRA, 1, MarketCategory.RARE_ITEMS, 320, 0, 5, true, true);
        reg("beacon", Items.BEACON, 1, MarketCategory.RARE_ITEMS, 380, 0, 7, true, true);
        reg("nether_star", Items.NETHER_STAR, 1, MarketCategory.RARE_ITEMS, 420, 0, 8, true, true);
        reg("dragon_egg", Items.DRAGON_EGG, 1, MarketCategory.RARE_ITEMS, 800, 0, 10, true, true);

        // --- Surplus Sell-Back (also buyable) ---
        reg("sell_cobblestone", Items.COBBLESTONE, 64, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);
        reg("sell_dirt", Items.DIRT, 64, MarketCategory.SELL_SURPLUS, 4, 2, 0, true, false);
        reg("sell_gravel", Items.GRAVEL, 64, MarketCategory.SELL_SURPLUS, 4, 2, 0, true, false);
        reg("sell_sand", Items.SAND, 64, MarketCategory.SELL_SURPLUS, 6, 3, 0, true, false);
        reg("sell_rotten_flesh", Items.ROTTEN_FLESH, 16, MarketCategory.SELL_SURPLUS, 6, 3, 0, true, false);
        reg("sell_bone", Items.BONE, 16, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);
        reg("sell_string", Items.STRING, 16, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);
        reg("sell_gunpowder", Items.GUNPOWDER, 8, MarketCategory.SELL_SURPLUS, 12, 6, 0, true, false);
        reg("sell_wheat", Items.WHEAT, 16, MarketCategory.SELL_SURPLUS, 10, 5, 0, true, false);
        reg("sell_oak_log", Items.OAK_LOG, 16, MarketCategory.SELL_SURPLUS, 12, 6, 0, true, false);
        reg("sell_cherry_log", Items.CHERRY_LOG, 16, MarketCategory.SELL_SURPLUS, 12, 6, 0, true, false);
        reg("sell_flint", Items.FLINT, 32, MarketCategory.SELL_SURPLUS, 6, 3, 0, true, false);
        reg("sell_iron_nugget", Items.IRON_NUGGET, 32, MarketCategory.SELL_SURPLUS, 6, 3, 0, true, false);
        reg("sell_gold_nugget", Items.GOLD_NUGGET, 16, MarketCategory.SELL_SURPLUS, 10, 5, 0, true, false);
        reg("sell_leather", Items.LEATHER, 16, MarketCategory.SELL_SURPLUS, 10, 5, 0, true, false);
        reg("sell_feather", Items.FEATHER, 16, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);
        reg("sell_egg", Items.EGG, 16, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);
        reg("sell_ink_sac", Items.INK_SAC, 16, MarketCategory.SELL_SURPLUS, 8, 4, 0, true, false);

        // --- Extended assortment: every concrete, dye, wool and carpet colour ---
        for (DyeColor dye : DyeColor.values()) {
            String id = dye.getName();
            reg(id + "_concrete", Items.CONCRETE.pick(dye), 32, MarketCategory.BUILDING_DECOR, 10, 0, 0, true, false);
            reg(id + "_dye", Items.DYE.pick(dye), 16, MarketCategory.BUILDING_DECOR, 4, 0, 0, true, false);
            reg(id + "_wool", Items.WOOL.pick(dye), 32, MarketCategory.BUILDING_DECOR, 8, 0, 0, true, false);
            reg(id + "_carpet", Items.CARPET.pick(dye), 24, MarketCategory.BUILDING_DECOR, 6, 0, 0, true, false);
            reg(id + "_concrete_powder", Items.CONCRETE_POWDER.pick(dye), 32, MarketCategory.BUILDING_DECOR, 8, 0, 0, true, false);
        }
    }

    private static MarketCategory classifyVanilla(String path, Item item) {
        if (item.components().has(DataComponents.FOOD) || PRODUCE_EXACT.contains(path)
                || (endsWithAny(path, "_seeds", "_sapling", "_leaves", "_tulip", "_berries", "_petals")
                && !path.endsWith("_block"))) {
            return MarketCategory.PRODUCE_FARM;
        }
        if (RARE_AUTO.contains(path) || path.endsWith("_head") || path.endsWith("_skull")) {
            return MarketCategory.RARE_ITEMS;
        }
        if (endsWithAny(path, "_ore", "_ingot", "_nugget") || MINING_EXACT.contains(path)) {
            return MarketCategory.MINING_ORES;
        }
        if (TOOL_EXACT.contains(path) || endsWithAny(path, "_pickaxe", "_axe", "_shovel", "_hoe", "_sword",
                "_spear", "_helmet", "_chestplate", "_leggings", "_boots", "_horse_armor", "_nautilus_armor")) {
            return MarketCategory.TOOLS_COMBAT;
        }
        if (isRedstone(path)) {
            return MarketCategory.REDSTONE_TECH;
        }
        if (MISC_EXACT.contains(path) || path.startsWith("music_disc_") || endsWithAny(path,
                "_pottery_sherd", "_banner_pattern", "_smithing_template", "_bundle", "_harness", "_bucket", "_map")) {
            return MarketCategory.MISC;
        }
        if (BUILDING_MATERIAL_ITEMS.contains(path) || endsWithAny(path, "_boat", "_raft")) {
            return MarketCategory.BUILDING_DECOR;
        }
        return item instanceof BlockItem ? MarketCategory.BUILDING_DECOR : MarketCategory.MISC;
    }

    private static boolean isRedstone(String path) {
        if (endsWithAny(path, "_button", "_pressure_plate")) {
            return true;
        }
        if (path.startsWith("redstone")) {
            return true;
        }
        if (endsWithAny(path, "_bulb", "lightning_rod")) {
            return true;
        }
        if (endsWithAny(path, "piston", "dispenser", "dropper", "hopper", "crafter", "observer", "lever",
                "target", "repeater", "comparator", "jukebox", "trapped_chest", "lodestone", "daylight_detector",
                "tripwire_hook", "note_block", "tnt", "rail", "minecart")) {
            return true;
        }
        return path.contains("sculk_sensor") || path.contains("sculk_shrieker") || path.contains("sculk_catalyst");
    }

    private static boolean endsWithAny(String path, String... suffixes) {
        for (String suffix : suffixes) {
            if (path.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static int autoPrice(String path, Item item, MarketCategory cat) {
        return switch (cat) {
            case PRODUCE_FARM -> producePrice(path);
            case BUILDING_DECOR -> buildingPrice(path);
            case MINING_ORES -> mineralPrice(path);
            case TOOLS_COMBAT -> toolPrice(path);
            case REDSTONE_TECH -> redstonePrice(path);
            case MISC -> miscPrice(path);
            case RARE_ITEMS -> 120;
            default -> 8;
        };
    }

    private static int producePrice(String path) {
        if (endsWithAny(path, "_seeds", "_sapling", "propagule", "_leaves")) {
            return 4;
        }
        return 6;
    }

    private static int metalPrice(String path) {
        if (path.contains("netherite")) return 120;
        if (path.contains("diamond")) return 45;
        if (path.contains("emerald")) return 30;
        if (path.contains("gold")) return 22;
        if (path.contains("iron")) return 16;
        if (path.contains("copper")) return 12;
        if (path.contains("lapis")) return 14;
        if (path.contains("redstone")) return 12;
        if (path.contains("quartz")) return 12;
        if (path.contains("coal")) return 10;
        if (path.contains("sulfur")) return 8;
        if (path.contains("cinnabar")) return 10;
        return 8;
    }

    private static int mineralPrice(String path) {
        int exact = switch (path) {
            case "amethyst_shard" -> 14;
            case "glowstone_dust" -> 12;
            case "obsidian" -> 20;
            case "crying_obsidian" -> 24;
            case "ancient_debris" -> 160;
            case "netherite_scrap" -> 120;
            case "flint", "clay_ball" -> 4;
            case "prismarine_shard" -> 10;
            case "prismarine_crystals", "quartz" -> 14;
            case "sulfur" -> 8;
            case "cinnabar" -> 10;
            case "potent_sulfur" -> 16;
            default -> 0;
        };
        if (exact > 0) {
            return exact;
        }
        if (path.endsWith("_nugget")) {
            return 6;
        }
        if (path.equals("amethyst_block")) {
            return 40;
        }
        if (path.endsWith("_ore")) {
            String base = path.substring(0, path.length() - 4);
            return Math.max(8, metalPrice(base));
        }
        if (path.endsWith("_block") || path.endsWith("_ingot") || path.startsWith("raw_")) {
            int base = metalPrice(path);
            return path.endsWith("_block") ? Math.min(600, base * 4) : base;
        }
        return 10;
    }

    private static int toolPrice(String path) {
        int base = switch (path) {
            case "bow" -> 18;
            case "crossbow" -> 24;
            case "arrow" -> 6;
            case "spectral_arrow" -> 10;
            case "tipped_arrow" -> 14;
            case "shears" -> 18;
            case "flint_and_steel" -> 20;
            case "fishing_rod", "carrot_on_a_stick", "warped_fungus_on_a_stick" -> 18;
            case "brush", "spyglass" -> 16;
            case "compass" -> 14;
            case "recovery_compass", "clock" -> 20;
            case "lead" -> 14;
            case "bucket" -> 22;
            default -> 0;
        };
        if (base > 0) {
            return base;
        }
        if (path.startsWith("netherite_")) return 140;
        if (path.startsWith("diamond_")) return 70;
        if (path.startsWith("golden_")) return 36;
        if (path.startsWith("iron_") || path.startsWith("chainmail_")) return 26;
        if (path.startsWith("copper_")) return 20;
        if (path.startsWith("turtle_") || path.startsWith("leather_")) return 16;
        if (path.startsWith("stone_")) return 12;
        if (path.startsWith("wooden_")) return 8;
        return 22;
    }

    private static int redstonePrice(String path) {
        if (path.endsWith("_button")) return 6;
        if (path.endsWith("_pressure_plate")) {
            return path.startsWith("light_weighted") || path.startsWith("heavy_weighted") ? 14 : 8;
        }
        if (path.endsWith("_bulb")) return 20;
        if (path.endsWith("lightning_rod")) return 16;
        if (path.contains("minecart")) {
            if (path.contains("hopper")) return 36;
            if (path.contains("tnt")) return 28;
            if (path.contains("chest")) return 22;
            return 20;
        }
        if (path.endsWith("_rail")) {
            if (path.equals("rail")) return 10;
            return path.contains("powered") || path.contains("activator") ? 18 : 14;
        }
        if (path.contains("sculk_sensor")) return path.startsWith("calibrated") ? 30 : 26;
        if (path.contains("sculk_shrieker")) return 30;
        if (path.contains("sculk_catalyst")) return 28;
        int exact = switch (path) {
            case "redstone" -> 8;
            case "redstone_torch" -> 8;
            case "redstone_lamp" -> 18;
            case "redstone_block" -> 60;
            case "repeater" -> 16;
            case "comparator" -> 16;
            case "sticky_piston" -> 26;
            case "piston" -> 24;
            case "dispenser", "dropper" -> 20;
            case "hopper" -> 34;
            case "crafter" -> 30;
            case "observer" -> 30;
            case "daylight_detector" -> 18;
            case "note_block" -> 14;
            case "jukebox" -> 24;
            case "tnt" -> 20;
            case "trapped_chest" -> 12;
            case "lodestone" -> 40;
            case "lever" -> 6;
            case "target" -> 10;
            case "tripwire_hook" -> 8;
            default -> 0;
        };
        return exact > 0 ? exact : 14;
    }

    private static int miscPrice(String path) {
        if (path.startsWith("music_disc_")) return 40;
        if (path.endsWith("_smithing_template")) return path.startsWith("netherite") ? 120 : 60;
        if (path.endsWith("_banner_pattern")) return 18;
        if (path.endsWith("_pottery_sherd")) return 12;
        if (path.endsWith("_bundle")) return 14;
        if (path.endsWith("_harness")) return 18;
        if (path.endsWith("_map")) return 20;
        if (path.endsWith("_bucket")) {
            return path.equals("water_bucket") || path.equals("lava_bucket") ? 20 : 26;
        }
        if (path.equals("potion") || path.equals("splash_potion") || path.equals("lingering_potion")) return 16;
        if (path.equals("ominous_bottle") || path.equals("ominous_trial_key")) return 28;
        int exact = switch (path) {
            case "experience_bottle" -> 20;
            case "brewing_stand" -> 26;
            case "enchanting_table" -> 60;
            case "cauldron" -> 28;
            case "ender_chest" -> 40;
            case "disc_fragment_5" -> 24;
            case "trial_key" -> 24;
            case "nautilus_shell" -> 24;
            case "breeze_rod" -> 20;
            case "firework_rocket" -> 10;
            case "map" -> 8;
            case "bundle" -> 14;
            default -> 0;
        };
        if (exact > 0) {
            return exact;
        }
        if (path.equals("book") || path.equals("writable_book") || path.equals("written_book")
                || path.equals("paper") || path.equals("filled_map")) {
            return 6;
        }
        if (path.equals("honeycomb") || path.equals("glass_bottle")) {
            return 8;
        }
        return 8;
    }

    private static int buildingPrice(String path) {
        if (path.contains("waxed") || path.contains("copper")) return 12;
        if (path.contains("quartz")) return 14;
        if (path.contains("obsidian")) return 24;
        if (path.contains("shulker_box")) return 30;
        if (path.contains("anvil")) return 30;
        if (path.contains("_bed")) return 14;
        if (path.contains("banner")) return 12;
        if (path.contains("candle")) return 8;
        if (path.contains("terracotta") || path.contains("concrete") || path.contains("glazed")) return 10;
        if (path.contains("wool") || path.contains("carpet") || path.contains("glass")) return 8;
        if (path.contains("planks") || path.contains("_log") || path.contains("_wood") || path.contains("_stem")
                || path.contains("hyphae") || path.contains("bamboo")) return 6;
        if (path.contains("shelf")) return 12;
        if (path.contains("stone") || path.contains("cobble") || path.contains("deepslate") || path.contains("brick")) {
            return 6;
        }
        if (path.contains("sculk")) return 14;
        if (path.contains("torch") || path.contains("lantern") || path.contains("glowstone")
                || path.contains("froglight")) return 12;
        return 8;
    }

    private static int autoCount(Item item, int price) {
        int max = item.getDefaultMaxStackSize();
        if (max <= 1) {
            return 1;
        }
        if (price <= 6) return Math.min(max, 32);
        if (price <= 12) return Math.min(max, 16);
        if (price <= 24) return Math.min(max, 8);
        if (price <= 60) return Math.min(max, 4);
        return Math.min(max, 2);
    }

    private MarketCatalog() {
    }

    private static void reg(String id, Item item, int count, MarketCategory category,
                            int buyPrice, int sellPrice, int cooldownDays, boolean orderable, boolean rare) {
        OFFERS.add(new MarketOffer(id, item, count, category, buyPrice, sellPrice, cooldownDays, orderable, rare));
    }

    public static List<MarketOffer> getAll() {
        return Collections.unmodifiableList(OFFERS);
    }

    public static Optional<MarketOffer> findById(String id) {
        for (MarketOffer offer : OFFERS) {
            if (offer.id().equals(id)) {
                return Optional.of(offer);
            }
        }
        return Optional.empty();
    }

    public static List<MarketOffer> getDailyBuyDealCandidates() {
        List<MarketOffer> result = new ArrayList<>();
        for (MarketOffer offer : OFFERS) {
            if (offer.baseBuyPrice() > 0 && (offer.rare() || offer.baseBuyPrice() >= 12)) {
                result.add(offer);
            }
        }
        return result;
    }

    public static List<MarketOffer> getDailySellDealCandidates() {
        List<MarketOffer> result = new ArrayList<>();
        for (MarketOffer offer : OFFERS) {
            if (offer.baseSellPrice() > 0) {
                result.add(offer);
            }
        }
        return result;
    }
}
