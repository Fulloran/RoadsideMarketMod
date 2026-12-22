package com.fulloran.roadsidemarket.client;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.client.model.ObjModelLoader;
import com.fulloran.roadsidemarket.client.renderer.DepartmentVendorRenderer;
import com.fulloran.roadsidemarket.client.renderer.MarketGuardRenderer;
import com.fulloran.roadsidemarket.client.renderer.MobileSupplierRenderer;
import com.fulloran.roadsidemarket.client.screen.MarketScreen;
import com.fulloran.roadsidemarket.client.screen.WalletScreen;
import com.fulloran.roadsidemarket.network.MarketPayloads;
import com.fulloran.roadsidemarket.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedModelDeserializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class RoadsideMarketClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemDescriptions.register();
        UnbakedModelDeserializer.register(RoadsideMarketMod.id("obj"), new ObjModelLoader());

        EntityRenderers.register(ModEntities.MOBILE_SUPPLIER, MobileSupplierRenderer::new);
        EntityRenderers.register(ModEntities.DEPARTMENT_VENDOR, DepartmentVendorRenderer::new);
        EntityRenderers.register(ModEntities.MARKET_GUARD_GOLEM, MarketGuardRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(MarketPayloads.OpenCatalogPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> {
                Minecraft mc = context.client();
                if ("vending".equals(payload.sourceKey())) {
                    if (mc.gui.screen() instanceof com.fulloran.roadsidemarket.client.screen.VendingScreen existing) {
                        existing.updateData(payload);
                    } else {
                        mc.gui.setScreen(new com.fulloran.roadsidemarket.client.screen.VendingScreen(payload));
                    }
                } else if (mc.gui.screen() instanceof MarketScreen existing) {
                    existing.updateData(payload);
                } else {
                    mc.gui.setScreen(new MarketScreen(payload));
                }
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(MarketPayloads.OpenWalletPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> {
                Minecraft mc = context.client();
                if (mc.gui.screen() instanceof WalletScreen existing) {
                    existing.updateData(payload.storedCoins());
                } else {
                    mc.gui.setScreen(new WalletScreen(payload.storedCoins()));
                }
            });
        });
    }
}
