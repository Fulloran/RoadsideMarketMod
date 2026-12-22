package com.fulloran.roadsidemarket.network;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public final class MarketPayloads {
    private MarketPayloads() {
    }

    public record CooldownEntry(String offerId, long remainingDays) {
        public static final StreamCodec<RegistryFriendlyByteBuf, CooldownEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, CooldownEntry::offerId,
                ByteBufCodecs.VAR_LONG, CooldownEntry::remainingDays,
                CooldownEntry::new
        );
    }

    public record OrderInfo(String orderId, String offerId, int quantity, long readyDay, boolean ready) {
        public static final StreamCodec<RegistryFriendlyByteBuf, OrderInfo> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, OrderInfo::orderId,
                ByteBufCodecs.STRING_UTF8, OrderInfo::offerId,
                ByteBufCodecs.VAR_INT, OrderInfo::quantity,
                ByteBufCodecs.VAR_LONG, OrderInfo::readyDay,
                ByteBufCodecs.BOOL, OrderInfo::ready,
                OrderInfo::new
        );
    }

    public record OpenCatalogPayload(
            boolean canTrade,
            String defaultCategory,
            String sourceKey,
            long currentDay,
            String dailyDealBuyId,
            String dailyDealSellId,
            int playerCoins,
            boolean hasVipCard,
            List<CooldownEntry> cooldowns,
            List<OrderInfo> orders,
            Component notice,
            boolean noticeOk
    ) implements CustomPacketPayload {
        public static final Type<OpenCatalogPayload> TYPE = new Type<>(RoadsideMarketMod.id("open_catalog"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenCatalogPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public OpenCatalogPayload decode(RegistryFriendlyByteBuf buf) {
                boolean canTrade = buf.readBoolean();
                String defaultCategory = buf.readUtf();
                String sourceKey = buf.readUtf();
                long currentDay = buf.readVarLong();
                String dealBuy = buf.readUtf();
                String dealSell = buf.readUtf();
                int coins = buf.readVarInt();
                boolean vip = buf.readBoolean();
                int cdCount = buf.readVarInt();
                List<CooldownEntry> cds = new java.util.ArrayList<>(cdCount);
                for (int i = 0; i < cdCount; i++) {
                    cds.add(CooldownEntry.STREAM_CODEC.decode(buf));
                }
                int ordCount = buf.readVarInt();
                List<OrderInfo> ords = new java.util.ArrayList<>(ordCount);
                for (int i = 0; i < ordCount; i++) {
                    ords.add(OrderInfo.STREAM_CODEC.decode(buf));
                }
                Component notice = ComponentSerialization.STREAM_CODEC.decode(buf);
                boolean noticeOk = buf.readBoolean();
                return new OpenCatalogPayload(canTrade, defaultCategory, sourceKey, currentDay, dealBuy, dealSell, coins, vip, cds, ords, notice, noticeOk);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, OpenCatalogPayload val) {
                buf.writeBoolean(val.canTrade());
                buf.writeUtf(val.defaultCategory());
                buf.writeUtf(val.sourceKey());
                buf.writeVarLong(val.currentDay());
                buf.writeUtf(val.dailyDealBuyId());
                buf.writeUtf(val.dailyDealSellId());
                buf.writeVarInt(val.playerCoins());
                buf.writeBoolean(val.hasVipCard());
                buf.writeVarInt(val.cooldowns().size());
                for (CooldownEntry c : val.cooldowns()) {
                    CooldownEntry.STREAM_CODEC.encode(buf, c);
                }
                buf.writeVarInt(val.orders().size());
                for (OrderInfo o : val.orders()) {
                    OrderInfo.STREAM_CODEC.encode(buf, o);
                }
                ComponentSerialization.STREAM_CODEC.encode(buf, val.notice());
                buf.writeBoolean(val.noticeOk());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record MarketActionPayload(
            int actionType, // 0=BUY, 1=SELL, 2=PLACE_ORDER, 3=CLAIM_READY
            String offerId,
            int quantity,
            boolean canTradeContext,
            String sourceKey
    ) implements CustomPacketPayload {
        public static final Type<MarketActionPayload> TYPE = new Type<>(RoadsideMarketMod.id("market_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, MarketActionPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MarketActionPayload::actionType,
                ByteBufCodecs.STRING_UTF8, MarketActionPayload::offerId,
                ByteBufCodecs.VAR_INT, MarketActionPayload::quantity,
                ByteBufCodecs.BOOL, MarketActionPayload::canTradeContext,
                ByteBufCodecs.STRING_UTF8, MarketActionPayload::sourceKey,
                MarketActionPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CartLine(String offerId, int quantity) {
        public static final StreamCodec<RegistryFriendlyByteBuf, CartLine> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, CartLine::offerId,
                ByteBufCodecs.VAR_INT, CartLine::quantity,
                CartLine::new
        );
    }

    public record CartCheckoutPayload(
            List<CartLine> lines,
            boolean canTradeContext,
            String sourceKey
    ) implements CustomPacketPayload {
        public static final Type<CartCheckoutPayload> TYPE = new Type<>(RoadsideMarketMod.id("cart_checkout"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CartCheckoutPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public CartCheckoutPayload decode(RegistryFriendlyByteBuf buf) {
                int count = buf.readVarInt();
                List<CartLine> lines = new java.util.ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    lines.add(CartLine.STREAM_CODEC.decode(buf));
                }
                boolean canTrade = buf.readBoolean();
                String sourceKey = buf.readUtf();
                return new CartCheckoutPayload(lines, canTrade, sourceKey);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, CartCheckoutPayload val) {
                buf.writeVarInt(val.lines().size());
                for (CartLine line : val.lines()) {
                    CartLine.STREAM_CODEC.encode(buf, line);
                }
                buf.writeBoolean(val.canTradeContext());
                buf.writeUtf(val.sourceKey());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenWalletPayload(int storedCoins) implements CustomPacketPayload {
        public static final Type<OpenWalletPayload> TYPE = new Type<>(RoadsideMarketMod.id("open_wallet"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenWalletPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenWalletPayload::storedCoins,
                OpenWalletPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record WalletWithdrawPayload(int amount) implements CustomPacketPayload {
        public static final Type<WalletWithdrawPayload> TYPE = new Type<>(RoadsideMarketMod.id("wallet_withdraw"));

        public static final StreamCodec<RegistryFriendlyByteBuf, WalletWithdrawPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, WalletWithdrawPayload::amount,
                WalletWithdrawPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
