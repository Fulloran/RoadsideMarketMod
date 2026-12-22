package com.fulloran.roadsidemarket.economy;

public enum MarketCategory {
    ALL("all", "category.roadside_market.all"),
    PRODUCE_FARM("produce", "category.roadside_market.produce"),
    BUILDING_DECOR("building", "category.roadside_market.building"),
    MINING_ORES("mining", "category.roadside_market.mining"),
    TOOLS_COMBAT("tools", "category.roadside_market.tools"),
    REDSTONE_TECH("redstone", "category.roadside_market.redstone"),
    MISC("misc", "category.roadside_market.misc"),
    MODDED("modded", "category.roadside_market.modded"),
    ENCHANTED_BOOKS("books", "category.roadside_market.books"),
    RARE_ITEMS("rare", "category.roadside_market.rare"),
    SELL_SURPLUS("sell", "category.roadside_market.sell");

    private final String id;
    private final String translationKey;

    MarketCategory(String id, String translationKey) {
        this.id = id;
        this.translationKey = translationKey;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return translationKey;
    }

    public static MarketCategory fromId(String id) {
        for (MarketCategory c : values()) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return ALL;
    }
}
