package com.fulloran.roadsidemarket.world;

import com.fulloran.roadsidemarket.entity.MobileSupplierEntity;
import com.fulloran.roadsidemarket.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;

public final class MobileSupplierSpawner {
    private MobileSupplierSpawner() {
    }

    public static void register() {
        // Replace vanilla WanderingTrader arrivals with the Mobile Supplier carrying the full Catalog GUI
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof WanderingTrader trader && trader.tickCount == 0) {
                MobileSupplierEntity supplier = ModEntities.MOBILE_SUPPLIER.create(level, EntitySpawnReason.CONVERSION);
                if (supplier != null) {
                    supplier.setPos(trader.getX(), trader.getY(), trader.getZ());
                    supplier.setYRot(trader.getYRot());
                    supplier.setDespawnDelay(24000);
                    trader.discard();
                    level.addFreshEntity(supplier);
                    notifyNearbyPlayers(level, supplier);
                }
            }
        });
    }

    private static void notifyNearbyPlayers(ServerLevel level, MobileSupplierEntity supplier) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(supplier) <= 64.0 * 64.0) {
                player.sendSystemMessage(Component.translatable("message.roadside_market.supplier_arrived"));
            }
        }
    }
}
