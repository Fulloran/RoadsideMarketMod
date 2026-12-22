package com.fulloran.roadsidemarket.client;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;

import java.util.Set;

public final class ItemDescriptions {
    private static final Set<String> MOD_ITEMS = Set.of(
            "market_coin", "market_wallet", "market_credit_card", "market_phone",
            "order_receipt", "market_coffee", "market_soda", "vending_machine",
            "order_terminal", "delivery_mailbox", "parcel_crate",
            "market_display_counter", "market_sign");

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.isEmpty()) return;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if ("minecraft".equals(id.getNamespace())) return;
            String key;
            if ("roadside_market".equals(id.getNamespace()) && MOD_ITEMS.contains(id.getPath())) {
                key = "description.roadside_market." + id.getPath();
            } else if (stack.has(DataComponents.FOOD)) {
                key = "description.roadside_market.food";
            } else if (stack.getItem() instanceof BlockItem) {
                key = "description.roadside_market.block";
            } else {
                key = "description.roadside_market.item";
            }
            lines.add(Component.translatable(key + ".short").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable(net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? key + ".details" : "description.roadside_market.shift")
                    .withStyle(net.minecraft.ChatFormatting.AQUA));
        });
    }

    private ItemDescriptions() {}
}
