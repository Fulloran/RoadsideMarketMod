package com.fulloran.roadsidemarket.economy;

import com.fulloran.roadsidemarket.item.MarketWalletItem;
import com.fulloran.roadsidemarket.registry.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CurrencyHelper {
    private CurrencyHelper() {
    }

    public static int countLooseCoins(Player player) {
        int total = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_COIN)) {
                total += s.getCount();
            }
        }
        return total;
    }

    public static int countCoins(Player player) {
        int total = countLooseCoins(player);
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_WALLET)) {
                total += MarketWalletItem.getCoins(s);
            }
        }
        return total;
    }

    public static boolean hasVipCard(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_CREDIT_CARD)) {
                return true;
            }
        }
        return false;
    }

    public static boolean consumeLooseCoins(Player player, int amount) {
        if (amount <= 0) return true;
        if (countLooseCoins(player) < amount) return false;
        int remaining = amount;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_COIN)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        return true;
    }

    public static boolean consumeCoins(Player player, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (countCoins(player) < amount) {
            return false;
        }
        int remaining = amount;
        Inventory inv = player.getInventory();
        // First spend from wallets
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_WALLET)) {
                int stored = MarketWalletItem.getCoins(s);
                if (stored > 0) {
                    int take = Math.min(remaining, stored);
                    MarketWalletItem.setCoins(s, stored - take);
                    remaining -= take;
                }
            }
        }
        // Then spend loose coins
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_COIN)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        return true;
    }

    public static void giveCoins(Player player, int amount) {
        int remaining = amount;
        // Auto-deposit into first wallet if player carries one
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MARKET_WALLET)) {
                MarketWalletItem.setCoins(s, MarketWalletItem.getCoins(s) + remaining);
                return;
            }
        }
        giveCoinsDirect(player, remaining);
    }

    public static void giveCoinsDirect(Player player, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int batch = Math.min(64, remaining);
            ItemStack stack = new ItemStack(ModItems.MARKET_COIN, batch);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, null);
            }
            remaining -= batch;
        }
    }

    public static int countMatchingItems(Player player, Item item) {
        int total = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    public static boolean consumeItems(Player player, Item item, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (countMatchingItems(player, item) < amount) {
            return false;
        }
        int remaining = amount;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        return true;
    }

    public static void giveItemOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack.copy())) {
            player.drop(stack.copy(), false, null);
        }
    }
}
