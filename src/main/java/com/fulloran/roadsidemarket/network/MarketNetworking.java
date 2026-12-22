package com.fulloran.roadsidemarket.network;

import com.fulloran.roadsidemarket.economy.*;
import com.fulloran.roadsidemarket.registry.ModItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class MarketNetworking {
    public static final int ACTION_BUY = 0;
    public static final int ACTION_SELL = 1;
    public static final int ACTION_ORDER = 2;
    public static final int ACTION_CLAIM_READY = 3;

    private MarketNetworking() {
    }

    public static void registerPayloadsAndServerHandlers() {
        PayloadTypeRegistry.clientboundPlay().register(
                MarketPayloads.OpenCatalogPayload.TYPE,
                MarketPayloads.OpenCatalogPayload.STREAM_CODEC
        );
        PayloadTypeRegistry.serverboundPlay().register(
                MarketPayloads.MarketActionPayload.TYPE,
                MarketPayloads.MarketActionPayload.STREAM_CODEC
        );
        PayloadTypeRegistry.clientboundPlay().register(
                MarketPayloads.OpenWalletPayload.TYPE,
                MarketPayloads.OpenWalletPayload.STREAM_CODEC
        );
        PayloadTypeRegistry.serverboundPlay().register(
                MarketPayloads.WalletWithdrawPayload.TYPE,
                MarketPayloads.WalletWithdrawPayload.STREAM_CODEC
        );
        PayloadTypeRegistry.serverboundPlay().register(
                MarketPayloads.CartCheckoutPayload.TYPE,
                MarketPayloads.CartCheckoutPayload.STREAM_CODEC
        );

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.MarketActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleAction(player, payload));
        });

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.WalletWithdrawPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleWalletWithdraw(player, payload.amount()));
        });

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.CartCheckoutPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleCartCheckout(player, payload));
        });
    }

    private static void handleCartCheckout(ServerPlayer player, MarketPayloads.CartCheckoutPayload payload) {
        ServerLevel level = player.level();
        MarketWorldState state = MarketWorldState.get(level);
        state.ensureDailyDeals(level);
        boolean hasVip = CurrencyHelper.hasVipCard(player);

        if (!payload.canTradeContext()) {
            Component msg = Component.translatable("message.roadside_market.browse_only");
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, false, "all", payload.sourceKey(), msg, false);
            return;
        }
        if ("phone".equals(payload.sourceKey())) {
            Component msg = Component.translatable("message.roadside_market.phone_orders_only");
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, true, "all", payload.sourceKey(), msg, false);
            return;
        }

        Map<String, Integer> merged = new LinkedHashMap<>();
        for (MarketPayloads.CartLine line : payload.lines()) {
            if (line == null || line.offerId() == null) {
                continue;
            }
            int q = Math.max(1, Math.min(4096, line.quantity()));
            merged.merge(line.offerId(), q, (a, b) -> Math.min(4096, a + b));
            if (merged.size() >= 32) {
                break;
            }
        }

        int total = 0;
        int itemCount = 0;
        List<ItemStack> goods = new ArrayList<>();
        for (Map.Entry<String, Integer> e : merged.entrySet()) {
            Optional<MarketOffer> opt = MarketCatalog.findById(e.getKey());
            if (opt.isEmpty()) {
                continue;
            }
            MarketOffer offer = opt.get();
            if (offer.baseBuyPrice() <= 0 || offer.effectiveCooldownDays() > 0) {
                continue;
            }
            int qty = Math.min(e.getValue(), 64 * Math.max(1, offer.count()));
            total += offer.buyCost(qty, state.getDailyDealBuyId(), hasVip);
            goods.addAll(offer.createStacks(level.getServer(), qty));
            itemCount += qty;
        }
        if (goods.isEmpty()) {
            Component msg = Component.translatable("message.roadside_market.cart_empty");
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, true, "all", payload.sourceKey(), msg, false);
            return;
        }
        if (!CurrencyHelper.consumeCoins(player, total)) {
            Component msg = Component.translatable("message.roadside_market.not_enough_coins", total);
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, true, "all", payload.sourceKey(), msg, false);
            return;
        }
        for (ItemStack stack : goods) {
            CurrencyHelper.giveItemOrDrop(player, stack);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85f, 1.2f);
        Component done = Component.translatable("message.roadside_market.cart_bought", itemCount, total);
        player.sendOverlayMessage(done);
        openCatalogScreen(player, true, "all", payload.sourceKey(), done, true);
    }

    private static void handleWalletWithdraw(ServerPlayer player, int requested) {
        int amount = Math.max(1, Math.min(64 * 9, requested));
        ItemStack wallet = com.fulloran.roadsidemarket.item.MarketWalletItem.findWallet(player);
        if (wallet == null) {
            return;
        }
        int stored = com.fulloran.roadsidemarket.item.MarketWalletItem.getCoins(wallet);
        if (stored <= 0) {
            player.sendOverlayMessage(Component.translatable("message.roadside_market.wallet.empty"));
            ServerPlayNetworking.send(player, new MarketPayloads.OpenWalletPayload(0));
            return;
        }
        int take = Math.min(amount, stored);
        com.fulloran.roadsidemarket.item.MarketWalletItem.setCoins(wallet, stored - take);
        CurrencyHelper.giveCoinsDirect(player, take);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.1f);
        player.sendOverlayMessage(Component.translatable("message.roadside_market.wallet.withdrawn", take, stored - take));
        ServerPlayNetworking.send(player, new MarketPayloads.OpenWalletPayload(stored - take));
    }

    public static void openCatalogScreen(ServerPlayer player, boolean canTrade, String defaultCategory, String sourceKey) {
        openCatalogScreen(player, canTrade, defaultCategory, sourceKey, Component.empty(), false);
    }

    public static void openCatalogScreen(ServerPlayer player, boolean canTrade, String defaultCategory, String sourceKey,
                                         Component notice, boolean noticeOk) {
        ServerLevel level = player.level();
        MarketWorldState state = MarketWorldState.get(level);
        state.ensureDailyDeals(level);
        long today = MarketWorldState.currentGameDay(level);

        List<MarketPayloads.CooldownEntry> cooldowns = new ArrayList<>();
        for (MarketOffer offer : MarketCatalog.getAll()) {
            long rem = state.getRemainingCooldownDays(player.getUUID(), offer, today);
            if (rem > 0) {
                cooldowns.add(new MarketPayloads.CooldownEntry(offer.id(), rem));
            }
        }

        List<MarketPayloads.OrderInfo> orders = new ArrayList<>();
        for (MarketWorldState.DeliveryOrder o : state.getPendingOrdersForPlayer(player.getUUID())) {
            orders.add(new MarketPayloads.OrderInfo(o.orderId(), o.offerId(), o.quantity(), o.readyDay(), today >= o.readyDay()));
        }

        MarketPayloads.OpenCatalogPayload pkt = new MarketPayloads.OpenCatalogPayload(
                canTrade,
                defaultCategory,
                sourceKey,
                today,
                state.getDailyDealBuyId(),
                state.getDailyDealSellId(),
                CurrencyHelper.countCoins(player),
                CurrencyHelper.hasVipCard(player),
                cooldowns,
                orders,
                notice,
                noticeOk
        );
        ServerPlayNetworking.send(player, pkt);
    }

    private static void handleAction(ServerPlayer player, MarketPayloads.MarketActionPayload payload) {
        ServerLevel level = player.level();
        MarketWorldState state = MarketWorldState.get(level);
        state.ensureDailyDeals(level);
        long today = MarketWorldState.currentGameDay(level);
        boolean hasVip = CurrencyHelper.hasVipCard(player);
        boolean phoneOrder = "phone".equals(payload.sourceKey());
        Component notice = Component.empty();
        boolean noticeOk = false;

        if (phoneOrder) {
            Optional<BlockPos> mailbox = state.getPlayerMailbox(player.getUUID());
            if (mailbox.isEmpty() || !level.isLoaded(mailbox.get())
                    || !level.getBlockState(mailbox.get()).is(ModBlocks.DELIVERY_MAILBOX)) {
                Component msg = Component.translatable("message.roadside_market.phone_mailbox_required");
                player.sendSystemMessage(msg);
                openCatalogScreen(player, payload.canTradeContext(), "all", payload.sourceKey(), msg, false);
                return;
            }
        }

        if (payload.actionType() == ACTION_CLAIM_READY) {
            if (phoneOrder) {
                player.sendSystemMessage(Component.translatable("message.roadside_market.phone_collect_mailbox"));
            } else {
                DeliveryManager.tryClaimReadyOrdersAt(level, player, player.blockPosition());
            }
            openCatalogScreen(player, payload.canTradeContext(), "all", payload.sourceKey());
            return;
        }

        if (!payload.canTradeContext()) {
            Component msg = Component.translatable("message.roadside_market.browse_only");
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, false, "all", payload.sourceKey(), msg, false);
            return;
        }

        Optional<MarketOffer> offerOpt = MarketCatalog.findById(payload.offerId());
        if (offerOpt.isEmpty()) {
            return;
        }
        MarketOffer offer = offerOpt.get();
        if ("vending".equals(payload.sourceKey()) &&
                (!com.fulloran.roadsidemarket.economy.VendingProducts.IDS.contains(offer.id()) || payload.actionType() != ACTION_BUY)) {
            return;
        }
        int qty = Math.max(1, Math.min(4096, payload.quantity()));

        if (phoneOrder && payload.actionType() == ACTION_SELL) {
            Component msg = Component.translatable("message.roadside_market.phone_orders_only");
            player.sendOverlayMessage(msg);
            openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), msg, false);
            return;
        }

        int actionType = phoneOrder && payload.actionType() == ACTION_BUY ? ACTION_ORDER : payload.actionType();
        if (actionType == ACTION_BUY) {
            if (offer.baseBuyPrice() <= 0) return;
            qty = Math.min(qty, 64 * Math.max(1, offer.count()));
            if (offer.effectiveCooldownDays() > 0) {
                qty = Math.min(qty, Math.max(1, offer.count()));
                long rem = state.getRemainingCooldownDays(player.getUUID(), offer, today);
                if (rem > 0) {
                    Component msg = Component.translatable("message.roadside_market.on_cooldown", rem);
                    player.sendOverlayMessage(msg);
                    notice = msg;
                    openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, false);
                    return;
                }
            }
            int totalCost = offer.buyCost(qty, state.getDailyDealBuyId(), hasVip);
            if (!CurrencyHelper.consumeCoins(player, totalCost)) {
                Component msg = Component.translatable("message.roadside_market.not_enough_coins", totalCost);
                player.sendOverlayMessage(msg);
                notice = msg;
                openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, false);
                return;
            }
            for (ItemStack stack : offer.createStacks(level.getServer(), qty)) {
                CurrencyHelper.giveItemOrDrop(player, stack);
            }
            if (offer.effectiveCooldownDays() > 0) {
                state.recordPurchase(player.getUUID(), offer.id(), today);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85f, 1.2f);
            Component msg = Component.translatable("message.roadside_market.bought_success",
                    offer.createStack(level.getServer()).getHoverName(), totalCost);
            player.sendOverlayMessage(msg);
            notice = msg;
            noticeOk = true;

        } else if (payload.actionType() == ACTION_SELL) {
            if (offer.baseSellPrice() <= 0) return;
            qty = Math.min(qty, 64 * Math.max(1, offer.count()));
            int earned = offer.sellEarn(qty, state.getDailyDealSellId());
            if (earned <= 0) return;
            int requiredItems = qty;
            if (!CurrencyHelper.consumeItems(player, offer.item(), requiredItems)) {
                Component msg = Component.translatable("message.roadside_market.not_enough_items", requiredItems);
                player.sendOverlayMessage(msg);
                notice = msg;
                openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, false);
                return;
            }
            CurrencyHelper.giveCoins(player, earned);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.25f);
            Component msg = Component.translatable("message.roadside_market.sold_success", earned);
            player.sendOverlayMessage(msg);
            notice = msg;
            noticeOk = true;

        } else if (actionType == ACTION_ORDER) {
            if (!offer.orderable() || offer.baseBuyPrice() <= 0) return;
            qty = Math.min(qty, 64 * Math.max(1, offer.count()));
            if (offer.effectiveCooldownDays() > 0) {
                qty = Math.min(qty, Math.max(1, offer.count()));
                long rem = state.getRemainingCooldownDays(player.getUUID(), offer, today);
                if (rem > 0) {
                    Component msg = Component.translatable("message.roadside_market.on_cooldown", rem);
                    player.sendOverlayMessage(msg);
                    notice = msg;
                    openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, false);
                    return;
                }
            }
            int totalCost = offer.buyCost(qty, state.getDailyDealBuyId(), hasVip);
            if (!CurrencyHelper.consumeCoins(player, totalCost)) {
                Component msg = Component.translatable("message.roadside_market.not_enough_coins", totalCost);
                player.sendOverlayMessage(msg);
                notice = msg;
                openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, false);
                return;
            }
            long delayDays = hasVip
                    ? com.fulloran.roadsidemarket.RoadsideMarketConfig.vipDeliveryDelayDays
                    : com.fulloran.roadsidemarket.RoadsideMarketConfig.deliveryDelayDays;
            long readyDay = today + delayDays;
            MarketWorldState.DeliveryOrder order = state.addOrder(player.getUUID(), offer.id(), qty, readyDay);
            if (offer.effectiveCooldownDays() > 0) {
                state.recordPurchase(player.getUUID(), offer.id(), today);
            }
            // Give thermal order receipt
            ItemStack receipt = new ItemStack(ModItems.ORDER_RECEIPT);
            receipt.set(DataComponents.CUSTOM_NAME, Component.translatable("item.roadside_market.order_receipt"));
            receipt.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatable("tooltip.roadside_market.receipt_status",
                            Component.translatable("tooltip.roadside_market.receipt_paid")),
                    Component.translatable("tooltip.roadside_market.receipt_id", order.orderId()),
                    Component.translatable("tooltip.roadside_market.receipt_item", offer.createStack(level.getServer()).getHoverName(), qty),
                    Component.translatable("tooltip.roadside_market.receipt_total", totalCost),
                    Component.translatable("tooltip.roadside_market.receipt_ready_day", readyDay),
                    Component.translatable("tooltip.roadside_market.receipt_mailbox", state.getPlayerMailbox(player.getUUID()).map(p -> p.getX() + ", " + p.getY() + ", " + p.getZ()).orElse("-")),
                    Component.translatable("tooltip.roadside_market.receipt_collect")
            )));
            CurrencyHelper.giveItemOrDrop(player, receipt);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.0f);
            Component placed = Component.translatable("message.roadside_market.order_placed",
                    order.orderId(), delayDays);
            player.sendSystemMessage(placed);
            notice = placed;
            noticeOk = true;
        }

        openCatalogScreen(player, payload.canTradeContext(), offer.category().id(), payload.sourceKey(), notice, noticeOk);
    }
}
