package com.fulloran.roadsidemarket.client.screen;

import com.fulloran.roadsidemarket.network.MarketPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class WalletScreen extends Screen {
    private static final int PANEL_W = 240;
    private static final int PANEL_H = 160;

    private int storedCoins;
    private int qty = 1;
    private long openedAtMs;
    private long balancePulseAtMs;
    private long qtyChangedAtMs;
    private int left;
    private int top;

    public WalletScreen(int storedCoins) {
        super(Component.translatable("screen.roadside_market.wallet_title"));
        this.storedCoins = Math.max(0, storedCoins);
        this.qty = this.storedCoins > 0 ? Math.min(64, this.storedCoins) : 1;
    }

    public void updateData(int newStored) {
        this.storedCoins = Math.max(0, newStored);
        this.qty = Math.max(1, Math.min(this.qty, Math.max(1, this.storedCoins)));
        this.balancePulseAtMs = System.currentTimeMillis();
        this.qtyChangedAtMs = this.balancePulseAtMs;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAtMs == 0L) {
            this.openedAtMs = System.currentTimeMillis();
        }
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
    }

    private int maxQty() {
        return Math.max(1, storedCoins);
    }

    private void setQty(int value) {
        int clamped = Math.max(1, Math.min(maxQty(), value));
        if (clamped != qty) {
            qty = clamped;
            qtyChangedAtMs = System.currentTimeMillis();
        }
    }

    private void changeQty(int delta) {
        setQty(qty + delta);
    }

    private void doWithdraw() {
        if (storedCoins <= 0) return;
        int amount = Math.min(qty, storedCoins);
        if (amount <= 0) return;
        ClientPlayNetworking.send(new MarketPayloads.WalletWithdrawPayload(amount));
        qtyChangedAtMs = System.currentTimeMillis();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float t = Math.min(1.0f, Math.max(0.0f, (now - openedAtMs) / 170.0f));
        float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        int animOffsetY = (int) ((1.0f - ease) * 12.0f);

        gui.pose().pushMatrix();
        gui.pose().translate(0.0f, (float) animOffsetY);

        int pageBg = 0xFFF4F6F9;
        int pageBorder = 0xFFCBD5E1;
        int cardBg = 0xFFFFFFFF;
        int cardBorder = 0xFFE2E8F0;
        int textPrimary = 0xFF0F172A;
        int textMuted = 0xFF64748B;

        gui.fill(left - 1, top - 1, left + PANEL_W + 1, top + PANEL_H + 1, pageBorder);
        gui.fill(left, top, left + PANEL_W, top + PANEL_H, pageBg);

        // Header
        gui.fill(left, top, left + PANEL_W, top + 24, 0xFF181A1F);
        gui.fill(left + 8, top + 6, left + 20, top + 18, 0xFFFACC15);
        gui.centeredText(this.font, "C", left + 14, top + 8, 0xFF0F172A);
        gui.text(this.font, Component.translatable("screen.roadside_market.wallet_title"), left + 26, top + 8, 0xFFFFFFFF, false);
        drawButton(gui, left + PANEL_W - 20, top + 4, 16, 16, "X", 0xFFDC2626, mouseX, mouseY, true);

        // Balance card
        int balancePulse = (int) Math.min(1.0f, Math.max(0.0f, 1.0f - (now - balancePulseAtMs) / 420.0f));
        int balanceColor = lerpColor(0xFF15803D, 0xFF4ADE80, balancePulse);
        int bx = left + 10;
        int by = top + 30;
        int bw = PANEL_W - 20;
        gui.fill(bx, by, bx + bw, by + 22, balancePulse > 0 ? lerpColor(0xFFF0FDF4, 0xFFDCFCE7, balancePulse) : 0xFFF0FDF4);
        gui.outline(bx, by, bw, 22, cardBorder);
        gui.centeredText(this.font, Component.translatable("screen.roadside_market.wallet_balance", storedCoins).getString(),
                bx + bw / 2, by + 7, balanceColor);

        // Qty selector row
        int rowY = top + 58;
        boolean canMinus = qty > 1;
        boolean canPlus = qty < maxQty();
        drawButton(gui, left + 54, rowY, 22, 20, "-", 0xFF334155, mouseX, mouseY, canMinus);
        drawButton(gui, left + 164, rowY, 22, 20, "+", 0xFF334155, mouseX, mouseY, canPlus);

        float qtyFlash = Math.max(0.0f, 1.0f - (now - qtyChangedAtMs) / 260.0f);
        int qtyColor = lerpColor(textPrimary, 0xFF16A34A, qtyFlash);
        String qtyText = "x" + qty;
        gui.centeredText(this.font, qtyText, left + 120, rowY + 6, qtyColor);
        if (qtyFlash > 0.02f) {
            int tw = this.font.width(qtyText);
            int half = (int) ((tw / 2f + 4) * qtyFlash);
            gui.fill(left + 120 - half, rowY + 17, left + 120 + half, rowY + 18, 0xFF16A34A);
        }

        // Preset chips
        int chipY = top + 84;
        int[] presets = {1, 16, 64};
        int cx = left + 29;
        for (int p : presets) {
            int w = p == 64 ? 40 : 34;
            boolean enabled = p <= maxQty();
            boolean sel = qty == p;
            drawButton(gui, cx, chipY, w, 16, String.valueOf(p), sel ? 0xFF0284C7 : 0xFF475569, mouseX, mouseY, enabled);
            cx += w + 6;
        }
        boolean allSel = qty == maxQty() && maxQty() != 1 && maxQty() != 16 && maxQty() != 64;
        drawButton(gui, cx, chipY, 56, 16, Component.translatable("screen.roadside_market.wallet_max").getString(),
                allSel ? 0xFF0284C7 : 0xFF475569, mouseX, mouseY, storedCoins > 0);

        // Withdraw CTA
        int btnY = top + 108;
        boolean canWithdraw = storedCoins > 0;
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 260.0);
        int btnColor = canWithdraw ? lerpColor(0xFF16A34A, 0xFF22C55E, pulse * 0.5f) : 0xFF94A3B8;
        drawButton(gui, left + 20, btnY, PANEL_W - 40, 24,
                Component.translatable("screen.roadside_market.wallet_withdraw", Math.min(qty, storedCoins)).getString(),
                btnColor, mouseX, mouseY, canWithdraw);

        // Footer hint
        gui.centeredText(this.font, Component.translatable("screen.roadside_market.wallet_tip"), left + PANEL_W / 2, top + 140, textMuted);

        gui.pose().popMatrix();
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int ca = (int) (aa + (ba - aa) * t);
        int cr = (int) (ar + (br - ar) * t);
        int cg = (int) (ag + (bg - ag) * t);
        int cb = (int) (ab + (bb - ab) * t);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
    }

    private void drawButton(GuiGraphicsExtractor gui, int x, int y, int w, int h, String label, int color, int mx, int my, boolean enabled) {
        boolean hover = enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;
        int drawY = hover ? y - 1 : y;
        int c = hover ? lighten(color, 0.16f) : color;
        if (!enabled) {
            c = 0xFF94A3B8;
        }
        gui.fill(x, drawY, x + w, drawY + h, c);
        if (hover) {
            gui.outline(x - 1, drawY - 1, w + 2, h + 2, 0xAAFFFFFF);
        }
        gui.centeredText(this.font, label, x + w / 2, drawY + (h - 8) / 2, enabled ? 0xFFFFFFFF : 0xFF475569);
    }

    private static int lighten(int color, float amount) {
        int a = (color >>> 24) & 0xFF;
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        r = Math.min(255, (int) (r + (255 - r) * amount));
        g = Math.min(255, (int) (g + (255 - g) * amount));
        b = Math.min(255, (int) (b + (255 - b) * amount));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 1) {
            return false;
        }
        double mx = event.x();
        double my = event.y();

        // Close chip
        if (mx >= left + PANEL_W - 20 && mx <= left + PANEL_W - 4 && my >= top + 4 && my <= top + 20) {
            onClose();
            return true;
        }
        if (mx < left || mx > left + PANEL_W || my < top || my > top + PANEL_H) {
            onClose();
            return true;
        }

        boolean shift = event.hasShiftDown();
        int step = shift ? 8 : 1;

        // - / +
        int rowY = top + 58;
        if (mx >= left + 54 && mx <= left + 76 && my >= rowY && my <= rowY + 20) {
            changeQty(-step);
            return true;
        }
        if (mx >= left + 164 && mx <= left + 186 && my >= rowY && my <= rowY + 20) {
            changeQty(step);
            return true;
        }

        // Presets
        int chipY = top + 84;
        int[] presets = {1, 16, 64};
        int cx = left + 29;
        for (int p : presets) {
            int w = p == 64 ? 40 : 34;
            if (mx >= cx && mx <= cx + w && my >= chipY && my <= chipY + 16) {
                if (p <= maxQty()) setQty(p);
                return true;
            }
            cx += w + 6;
        }
        if (mx >= cx && mx <= cx + 56 && my >= chipY && my <= chipY + 16) {
            setQty(maxQty());
            return true;
        }

        // Withdraw CTA
        int btnY = top + 108;
        if (mx >= left + 20 && mx <= left + PANEL_W - 20 && my >= btnY && my <= btnY + 24) {
            doWithdraw();
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() || (minecraft != null && minecraft.options.keyInventory.matches(event))) {
            onClose();
            return true;
        }
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (event.isLeft()) {
            changeQty(-(event.hasShiftDown() ? 8 : 1));
            return true;
        }
        if (event.isRight()) {
            changeQty(event.hasShiftDown() ? 8 : 1);
            return true;
        }
        if (event.isConfirmation()) {
            doWithdraw();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            changeQty(scrollY > 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
