package com.fulloran.roadsidemarket.economy;

import com.fulloran.roadsidemarket.block.entity.ParcelCrateBlockEntity;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class DeliveryManager {
    private DeliveryManager() {
    }

    public static void tickDeliveries(ServerLevel overworld) {
        if (overworld.getGameTime() % 100L != 0L) {
            return;
        }
        MarketWorldState state = MarketWorldState.get(overworld);
        state.ensureDailyDeals(overworld);
        long today = MarketWorldState.currentGameDay(overworld);

        for (MarketWorldState.DeliveryOrder order : state.getAllPendingOrders()) {
            if (today < order.readyDay()) {
                continue;
            }
            UUID playerUuid;
            try {
                playerUuid = UUID.fromString(order.playerUuid());
            } catch (IllegalArgumentException e) {
                state.markOrderDelivered(order.orderId());
                continue;
            }

            Optional<BlockPos> mailboxOpt = state.getPlayerMailbox(playerUuid);
            if (mailboxOpt.isPresent()) {
                BlockPos mailboxPos = mailboxOpt.get();
                if (overworld.isLoaded(mailboxPos) && overworld.getBlockState(mailboxPos).is(ModBlocks.DELIVERY_MAILBOX)) {
                    BlockPos dropSpot = findParcelSpotNear(overworld, mailboxPos);
                    if (dropSpot != null) {
                        spawnParcelCrate(overworld, dropSpot, order);
                        state.markOrderDelivered(order.orderId());
                        ServerPlayer player = overworld.getServer().getPlayerList().getPlayer(playerUuid);
                        if (player != null) {
                            player.sendSystemMessage(Component.translatable(
                                    "message.roadside_market.parcel_delivered_mailbox",
                                    dropSpot.getX(), dropSpot.getY(), dropSpot.getZ()));
                        }
                    }
                }
            }
        }
    }

    public static int tryClaimReadyOrdersAt(ServerLevel level, ServerPlayer player, BlockPos nearPos) {
        MarketWorldState state = MarketWorldState.get(level);
        Optional<BlockPos> boundMailbox = state.getPlayerMailbox(player.getUUID());
        if (boundMailbox.isEmpty() || !boundMailbox.get().equals(nearPos)
                || !level.isLoaded(nearPos)
                || !level.getBlockState(nearPos).is(ModBlocks.DELIVERY_MAILBOX)) {
            player.sendSystemMessage(Component.translatable("message.roadside_market.phone_collect_mailbox"));
            return 0;
        }
        long today = MarketWorldState.currentGameDay(level);
        int claimed = 0;

        for (MarketWorldState.DeliveryOrder order : state.getPendingOrdersForPlayer(player.getUUID())) {
            if (today >= order.readyDay()) {
                List<ItemStack> items = buildOrderItems(level, order);
                for (ItemStack s : items) {
                    CurrencyHelper.giveItemOrDrop(player, s);
                }
                state.markOrderDelivered(order.orderId());
                claimed++;
            }
        }
        if (claimed > 0) {
            level.playSound(null, nearPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0f, 1.15f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, nearPos.getX() + 0.5, nearPos.getY() + 1.0, nearPos.getZ() + 0.5, 14, 0.4, 0.4, 0.4, 0.03);
            player.sendSystemMessage(Component.translatable("message.roadside_market.orders_claimed", claimed));
        }
        return claimed;
    }

    private static BlockPos findParcelSpotNear(ServerLevel level, BlockPos center) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos candidate = center.relative(dir);
            if (level.getBlockState(candidate).isAir() && level.getBlockState(candidate.below()).isSolidRender()) {
                return candidate;
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos candidate = center.offset(dx, 0, dz);
                if (level.getBlockState(candidate).isAir() && level.getBlockState(candidate.below()).isSolidRender()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static void spawnParcelCrate(ServerLevel level, BlockPos pos, MarketWorldState.DeliveryOrder order) {
        level.setBlock(pos, ModBlocks.PARCEL_CRATE.defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof ParcelCrateBlockEntity be) {
            be.setParcelData(order.playerUuid(), order.orderId(), buildOrderItems(level, order));
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f, 1.2f);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 10, 0.25, 0.3, 0.25, 0.02);
    }

    private static List<ItemStack> buildOrderItems(ServerLevel level, MarketWorldState.DeliveryOrder order) {
        List<ItemStack> list = new ArrayList<>();
        MarketCatalog.findById(order.offerId()).ifPresent(offer -> {
            if (order.pieces()) {
                list.addAll(offer.createStacks(level.getServer(), order.quantity()));
            } else {
                for (int i = 0; i < Math.max(1, order.quantity()); i++) {
                    list.add(offer.createStack(level.getServer()));
                }
            }
        });
        return list;
    }
}
