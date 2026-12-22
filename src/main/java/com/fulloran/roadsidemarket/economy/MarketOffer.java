package com.fulloran.roadsidemarket.economy;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record MarketOffer(
        String id,
        Item item,
        int count,
        MarketCategory category,
        int baseBuyPrice,
        int baseSellPrice,
        int cooldownDays,
        boolean orderable,
        boolean rare,
        String specialTag
) {
    public MarketOffer(String id, Item item, int count, MarketCategory category,
                       int baseBuyPrice, int baseSellPrice, int cooldownDays,
                       boolean orderable, boolean rare) {
        this(id, item, count, category, baseBuyPrice, baseSellPrice, cooldownDays, orderable, rare, "");
    }

    public ItemStack createStack(MinecraftServer server) {
        return createStack(server, count);
    }

    public ItemStack createStack(MinecraftServer server, int amount) {
        ItemStack stack = new ItemStack(item, Math.max(1, amount));
        if (specialTag != null && specialTag.startsWith("ench:") && server != null) {
            String[] parts = specialTag.split(":");
            if (parts.length == 3) {
                var enchKey = net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(parts[1]));
                int lvl = Integer.parseInt(parts[2]);
                var enchReg = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                Optional<net.minecraft.core.Holder.Reference<Enchantment>> holder = enchReg.get(enchKey);
                if (holder.isPresent()) {
                    ItemEnchantments.Mutable mut = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                    mut.set(holder.get(), lvl);
                    stack.set(DataComponents.STORED_ENCHANTMENTS, mut.toImmutable());
                }
            }
        }
        return stack;
    }

    /** Splits a piece count into bundle-sized stacks plus a remainder stack. */
    public List<ItemStack> createStacks(MinecraftServer server, int pieces) {
        List<ItemStack> stacks = new ArrayList<>();
        int remaining = Math.max(0, pieces);
        int per = Math.max(1, count);
        while (remaining > 0) {
            int take = Math.min(per, remaining);
            stacks.add(createStack(server, take));
            remaining -= take;
        }
        return stacks;
    }

    /** Cost of buying {@code pieces} single items: the bundle price scaled proportionally, rounded up. */
    public int buyCost(int pieces, String dailyDealBuyId, boolean hasVipCard) {
        if (pieces <= 0) {
            return 0;
        }
        long unit = effectiveBuyPrice(dailyDealBuyId, hasVipCard);
        long per = Math.max(1, count);
        return (int) ((pieces * unit + per - 1) / per);
    }

    /** Coins earned for selling {@code pieces} single items: the bundle price scaled proportionally, rounded down. */
    public int sellEarn(int pieces, String dailyDealSellId) {
        if (pieces <= 0) {
            return 0;
        }
        long unit = effectiveSellPrice(dailyDealSellId);
        long per = Math.max(1, count);
        return (int) ((pieces * unit) / per);
    }

    public ItemStack createClientPreviewStack() {
        ItemStack stack = new ItemStack(item, count);
        if (specialTag != null && specialTag.startsWith("ench:")) {
            String[] parts = specialTag.split(":");
            if (parts.length == 3) {
                stack.set(DataComponents.CUSTOM_NAME,
                        net.minecraft.network.chat.Component.translatable("offer.roadside_market." + id));
            }
        }
        return stack;
    }

    public String itemIdString() {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return key.toString();
    }

    /** True for goods originating from third-party mods (shown under the "Modded" tab). */
    public boolean isModded() {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return !"minecraft".equals(key.getNamespace()) && !"roadside_market".equals(key.getNamespace());
    }

    public int effectiveCooldownDays() {
        if (cooldownDays <= 0) {
            return 0;
        }
        return Math.max(0, (int) Math.round(cooldownDays * com.fulloran.roadsidemarket.RoadsideMarketConfig.rareCooldownMultiplier));
    }

    public int effectiveBuyPrice(String dailyDealBuyId, boolean hasVipCard) {
        if (baseBuyPrice <= 0) {
            return 0;
        }
        double price = baseBuyPrice * com.fulloran.roadsidemarket.RoadsideMarketConfig.buyPriceMultiplier;
        if (id.equals(dailyDealBuyId)) {
            price *= com.fulloran.roadsidemarket.RoadsideMarketConfig.dailyDealDiscount;
        }
        if (hasVipCard) {
            price *= com.fulloran.roadsidemarket.RoadsideMarketConfig.vipDiscount;
        }
        return Math.max(1, (int) Math.round(price));
    }

    public int effectiveSellPrice(String dailyDealSellId) {
        if (baseSellPrice <= 0) {
            return 0;
        }
        double price = baseSellPrice * com.fulloran.roadsidemarket.RoadsideMarketConfig.sellPriceMultiplier;
        if (id.equals(dailyDealSellId)) {
            price *= com.fulloran.roadsidemarket.RoadsideMarketConfig.dailySurplusBonus;
        }
        return Math.max(1, (int) Math.round(price));
    }
}
