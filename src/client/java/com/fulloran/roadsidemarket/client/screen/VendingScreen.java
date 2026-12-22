package com.fulloran.roadsidemarket.client.screen;

import com.fulloran.roadsidemarket.economy.MarketCatalog;
import com.fulloran.roadsidemarket.economy.VendingProducts;
import com.fulloran.roadsidemarket.network.MarketNetworking;
import com.fulloran.roadsidemarket.network.MarketPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class VendingScreen extends Screen {
    private static final int W = 340, H = 216;
    private MarketPayloads.OpenCatalogPayload data;
    private int left, top;

    public VendingScreen(MarketPayloads.OpenCatalogPayload data) {
        super(Component.translatable("screen.roadside_market.vending_title"));
        this.data = data;
    }

    public void updateData(MarketPayloads.OpenCatalogPayload data) {
        this.data = data;
    }

    @Override
    protected void init() {
        super.init();
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mx, int my, float tick) {
        gui.fill(left, top, left + W, top + H, 0xFF182232);
        gui.outline(left, top, W, H, 0xFF64748B);
        gui.fill(left, top, left + W, top + 28, 0xFF111827);
        gui.text(font, title, left + 10, top + 9, 0xFFFFFFFF, false);
        gui.text(font, Component.translatable("screen.roadside_market.vending_balance", data.playerCoins()), left + 200, top + 9, 0xFF4ADE80, false);
        gui.text(font, "X", left + W - 14, top + 9, 0xFFEF4444, false);
        for (int i = 0; i < VendingProducts.IDS.size(); i++) {
            int x = left + 8 + (i % 2) * 154;
            int y = top + 36 + (i / 2) * 38;
            var opt = MarketCatalog.findById(VendingProducts.IDS.get(i));
            if (opt.isEmpty()) continue;
            var offer = opt.get();
            var stack = offer.createClientPreviewStack();
            boolean hover = mx >= x && mx < x + 148 && my >= y && my < y + 32;
            gui.fill(x, y, x + 148, y + 32, hover ? 0xFF344860 : 0xFF243246);
            gui.outline(x, y, 148, 32, 0xFF475569);
            gui.item(stack, x + 5, y + 8);
            if (hover) gui.setTooltipForNextFrame(font, stack, mx, my);
            String name = font.plainSubstrByWidth(stack.getHoverName().getString(), 121);
            gui.text(font, name, x + 26, y + 5, 0xFFFFFFFF, false);
            int price = offer.effectiveBuyPrice(data.dailyDealBuyId(), data.hasVipCard());
            gui.text(font, Component.translatable("screen.roadside_market.vending_price", price, offer.count()), x + 26, y + 21, 0xFF4ADE80, false);
        }
        gui.centeredText(font, Component.translatable("screen.roadside_market.vending_hint"), left + W / 2, top + 202, 0xFFCBD5E1);
        if (!data.notice().getString().isEmpty()) {
            gui.fill(left + 4, top + 194, left + W - 4, top + 215, 0xFF182232);
            gui.centeredText(font, data.notice(), left + W / 2, top + 202, data.noticeOk() ? 0xFF4ADE80 : 0xFFF87171);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.isEscape() || (minecraft != null && minecraft.options.keyInventory.matches(event))) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1) return super.mouseClicked(event, doubleClick);
        double x = event.x() - left, y = event.y() - top;
        if (x >= W - 24 && y >= 0 && y < 28) {
            onClose();
            return true;
        }
        for (int i = 0; i < VendingProducts.IDS.size(); i++) {
            int bx = 8 + (i % 2) * 154, by = 36 + (i / 2) * 38;
            if (x >= bx && x < bx + 148 && y >= by && y < by + 32) {
                var opt = MarketCatalog.findById(VendingProducts.IDS.get(i));
                if (opt.isPresent()) {
                    ClientPlayNetworking.send(new MarketPayloads.MarketActionPayload(
                            MarketNetworking.ACTION_BUY, VendingProducts.IDS.get(i),
                            Math.max(1, opt.get().count()), true, "vending"));
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
