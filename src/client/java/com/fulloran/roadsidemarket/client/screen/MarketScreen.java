package com.fulloran.roadsidemarket.client.screen;

import com.fulloran.roadsidemarket.economy.CurrencyHelper;
import com.fulloran.roadsidemarket.economy.MarketCatalog;
import com.fulloran.roadsidemarket.economy.MarketCategory;
import com.fulloran.roadsidemarket.economy.MarketOffer;
import com.fulloran.roadsidemarket.network.MarketNetworking;
import com.fulloran.roadsidemarket.network.MarketPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.*;

public class MarketScreen extends Screen {
    private static final int PANEL_W = 566;
    private static final int PANEL_H = 354;
    private static final int HEADER_H = 28;
    private static final int SIDEBAR_W = 92;
    private static final int SIDEBAR_ROW_H = 18;
    private static final int SIDEBAR_PITCH = 20;
    private static final int COLS = 4;
    private static final int ROWS = 3;
    private static final int CARD_W = 108;
    private static final int CARD_H = 84;
    private static final int CARD_GAP = 6;
    private static final int BANNER_H = 38;
    private static final int ORDERS_VISIBLE = 8;
    private static final int POPUP_W = 320;
    private static final int POPUP_H = 236;
    private static final int CART_VISIBLE = 6;
    private static final int CART_ROW_H = 34;

    private MarketPayloads.OpenCatalogPayload data;
    private MarketCategory activeCategory;
    private boolean showOrdersTab = false;
    private boolean showCartTab = false;
    private static final Map<String, Integer> CART = new LinkedHashMap<>();
    private boolean checkoutPending = false;
    private String searchText = "";
    private int scrollRow = 0;

    private EditBox searchBox;
    private final List<OfferRow> filteredOffers = new ArrayList<>();
    private final Map<String, Long> cooldownMap = new HashMap<>();
    private final Map<String, Float> liftAnim = new HashMap<>();
    private float scrollAnim = 0f;
    private float tabIndicatorRow = -1f;

    private int left;
    private int top;
    private long openedAtMs = 0L;
    private long categoryChangedAtMs = 0L;
    private long lastFrameMs = 0L;
    private static boolean darkTheme = false;

    private OfferRow buyPopupRow = null;
    private int buyPopupQty = 1;
    private long buyPopupOpenedAtMs = 0L;
    private long buyQtyAtMs = 0L;

    private String toastText = "";
    private int toastColor = 0xFF16A34A;
    private long toastAtMs = 0L;

    private record OfferRow(MarketOffer offer, ItemStack preview, int buyPrice, int sellPrice, long cooldownDays, boolean isDealBuy, boolean isDealSell) {
    }

    public MarketScreen(MarketPayloads.OpenCatalogPayload data) {
        super(Component.translatable("screen.roadside_market.title"));
        this.data = data;
        this.activeCategory = MarketCategory.fromId(data.defaultCategory());
        rebuildCooldowns();
    }

    public void updateData(MarketPayloads.OpenCatalogPayload newData) {
        this.data = newData;
        closeBuyPopup();
        rebuildCooldowns();
        rebuildFiltered();
        boolean hasNotice = newData.notice() != null && !newData.notice().getString().isEmpty();
        if (hasNotice) {
            this.toastText = newData.notice().getString();
            this.toastColor = newData.noticeOk() ? 0xFF16A34A : 0xFFDC2626;
            this.toastAtMs = System.currentTimeMillis();
        }
        if (checkoutPending && hasNotice) {
            if (newData.noticeOk()) {
                CART.clear();
            }
            checkoutPending = false;
        }
        CART.entrySet().removeIf(e -> {
            Optional<MarketOffer> o = MarketCatalog.findById(e.getKey());
            return o.isEmpty() || o.get().baseBuyPrice() <= 0 || o.get().effectiveCooldownDays() > 0;
        });
    }

    private void rebuildCooldowns() {
        cooldownMap.clear();
        for (MarketPayloads.CooldownEntry c : data.cooldowns()) {
            cooldownMap.put(c.offerId(), c.remainingDays());
        }
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAtMs == 0L) {
            this.openedAtMs = System.currentTimeMillis();
        }
        if (this.categoryChangedAtMs == 0L) {
            this.categoryChangedAtMs = this.openedAtMs;
        }
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;

        // White search bar inside top dark header (MCMARKET style)
        this.searchBox = new EditBox(this.font, left + 106, top + 6, 240, 16, Component.translatable("screen.roadside_market.search"));
        this.searchBox.setHint(Component.translatable("screen.roadside_market.search"));
        this.searchBox.setValue(this.searchText);
        this.searchBox.setResponder(text -> {
            this.searchText = text;
            this.scrollRow = 0;
            this.scrollAnim = 0f;
            this.categoryChangedAtMs = System.currentTimeMillis();
            rebuildFiltered();
        });
        addRenderableWidget(this.searchBox);

        rebuildFiltered();
    }

    private void rebuildFiltered() {
        filteredOffers.clear();
        String query = searchText == null ? "" : searchText.trim().toLowerCase(Locale.ROOT);
        for (MarketOffer offer : MarketCatalog.getAll()) {
            if (activeCategory == MarketCategory.MODDED) {
                if (!offer.isModded()) {
                    continue;
                }
            } else if (activeCategory != MarketCategory.ALL && offer.category() != activeCategory) {
                continue;
            }
            ItemStack preview = offer.createClientPreviewStack();
            if (!query.isEmpty()) {
                String name = preview.getHoverName().getString().toLowerCase(Locale.ROOT);
                String idStr = offer.id().toLowerCase(Locale.ROOT);
                if (!name.contains(query) && !idStr.contains(query)) {
                    continue;
                }
            }
            boolean dealBuy = offer.id().equals(data.dailyDealBuyId());
            boolean dealSell = offer.id().equals(data.dailyDealSellId());
            int bp = offer.effectiveBuyPrice(data.dailyDealBuyId(), data.hasVipCard());
            int sp = offer.effectiveSellPrice(data.dailyDealSellId());
            long cd = cooldownMap.getOrDefault(offer.id(), 0L);
            filteredOffers.add(new OfferRow(offer, preview, bp, sp, cd, dealBuy, dealSell));
        }
        filteredOffers.sort(Comparator
                .comparing((OfferRow r) -> r.preview().getHoverName().getString(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(r -> r.offer().id()));
        int totalRows = (filteredOffers.size() + COLS - 1) / COLS;
        int maxScroll = Math.max(0, totalRows - ROWS);
        if (scrollRow > maxScroll) {
            scrollRow = maxScroll;
            scrollAnim = scrollRow;
        }
    }

    private int liveCoins() {
        return this.minecraft != null && this.minecraft.player != null
                ? CurrencyHelper.countCoins(this.minecraft.player) : data.playerCoins();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        if (lastFrameMs == 0L) lastFrameMs = now;
        float dt = Math.min(100f, Math.max(1f, (float) (now - lastFrameMs)));
        lastFrameMs = now;

        float t = Math.min(1.0f, Math.max(0.0f, (now - this.openedAtMs) / 180.0f));
        float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        int animOffsetY = (int) ((1.0f - ease) * 16.0f);

        // Smooth scroll animation toward scrollRow
        float scrollK = 1f - (float) Math.exp(-dt / 55.0);
        scrollAnim += (scrollRow - scrollAnim) * scrollK;
        if (Math.abs(scrollRow - scrollAnim) < 0.002f) scrollAnim = scrollRow;

        gui.pose().pushMatrix();
        gui.pose().translate(0.0f, (float) animOffsetY);

        // Light/Dark modern web-store background
        int pageBg = darkTheme ? 0xFF0F172A : 0xFFF4F6F9;
        int pageBorder = darkTheme ? 0xFF334155 : 0xFFCBD5E1;
        int cardBg = darkTheme ? 0xFF1E293B : 0xFFFFFFFF;
        int cardBorder = darkTheme ? 0xFF334155 : 0xFFE2E8F0;
        int previewBg = darkTheme ? 0xFF0F172A : 0xFFF1F5F9;
        int textPrimary = darkTheme ? 0xFFF8FAFC : 0xFF0F172A;
        int textMuted = darkTheme ? 0xFF94A3B8 : 0xFF334155;

        gui.fill(left - 1, top - 1, left + PANEL_W + 1, top + PANEL_H + 1, pageBorder);
        gui.fill(left, top, left + PANEL_W, top + PANEL_H, pageBg);

        // Top Dark Header Bar (MCMARKET)
        gui.fill(left, top, left + PANEL_W, top + HEADER_H, 0xFF181A1F);
        float logoPulse = 0.5f + 0.5f * (float) Math.sin(now / 420.0);
        gui.fill(left + 8, top + 6, left + 24, top + 22, lerpColor(0xFF16A34A, 0xFF22C55E, logoPulse * 0.6f));
        gui.centeredText(this.font, "M", left + 16, top + 10, 0xFFFFFFFF);
        gui.text(this.font, "MCMARKET", left + 28, top + 10, 0xFFFFFFFF, false);

        // Theme toggle + Balance pill + Close button on right of header
        int liveCoins = liveCoins();
        String balText = liveCoins + " " + Component.translatable("screen.roadside_market.coins").getString()
                + (data.hasVipCard() ? " [VIP]" : "");
        int balW = this.font.width(balText) + 14;
        int balX = left + PANEL_W - 28 - balW;
        gui.fill(balX, top + 6, balX + balW, top + 22, 0xFF272A33);
        gui.text(this.font, balText, balX + 7, top + 10, 0xFF4ADE80, false);

        drawChip(gui, balX - 24, top + 6, 18, 16, darkTheme ? "☀" : "☾", 0xFF334155, mouseX, mouseY);
        drawChip(gui, left + PANEL_W - 22, top + 6, 16, 16, "X", 0xFFDC2626, mouseX, mouseY);

        super.extractRenderState(gui, mouseX, mouseY, partialTick);

        // Left Sidebar Card
        int sbX = left + 8;
        int sbY = top + HEADER_H + 8;
        int sbH = PANEL_H - HEADER_H - 16;
        gui.fill(sbX - 1, sbY - 1, sbX + SIDEBAR_W + 1, sbY + sbH + 1, cardBorder);
        gui.fill(sbX, sbY, sbX + SIDEBAR_W, sbY + sbH, cardBg);

        int catY0 = sbY + 6;
        MarketCategory[] cats = MarketCategory.values();
        int cartRowIdx = cats.length;
        int ordersRowIdx = cats.length + 1;
        int rowCount = cats.length + 2;
        int selectedRow = showCartTab ? cartRowIdx : (showOrdersTab ? ordersRowIdx : activeCategory.ordinal());
        if (tabIndicatorRow < 0f) tabIndicatorRow = selectedRow;
        float tabK = 1f - (float) Math.exp(-dt / 60.0);
        tabIndicatorRow += (selectedRow - tabIndicatorRow) * tabK;
        if (Math.abs(selectedRow - tabIndicatorRow) < 0.01f) tabIndicatorRow = selectedRow;
        int indY = catY0 + Math.round(tabIndicatorRow * SIDEBAR_PITCH);
        int indColor = showCartTab
                ? (darkTheme ? 0xFF14532D : 0xFFDCFCE7)
                : showOrdersTab
                ? (darkTheme ? 0xFF4C1D95 : 0xFFEDE9FE)
                : (darkTheme ? 0xFF1E3A8A : 0xFFE0F2FE);
        gui.fill(sbX + 4, indY, sbX + SIDEBAR_W - 4, indY + SIDEBAR_ROW_H, indColor);

        for (int idx = 0; idx < rowCount; idx++) {
            int ry = catY0 + idx * SIDEBAR_PITCH;
            boolean selected = idx == selectedRow;
            boolean hover = mouseX >= sbX + 4 && mouseX <= sbX + SIDEBAR_W - 4 && mouseY >= ry && mouseY <= ry + SIDEBAR_ROW_H;
            if (hover && !selected) {
                gui.fill(sbX + 4, ry, sbX + SIDEBAR_W - 4, ry + SIDEBAR_ROW_H, darkTheme ? 0xFF334155 : 0xFFF1F5F9);
            }
            String label;
            int color;
            if (idx < cats.length) {
                label = Component.translatable(cats[idx].translationKey()).getString();
                color = selected ? (darkTheme ? 0xFF7DD3FC : 0xFF0369A1) : textMuted;
            } else if (idx == cartRowIdx) {
                int cartCount = cartCount();
                label = Component.translatable("screen.roadside_market.cart_title").getString()
                        + (cartCount > 0 ? " (" + cartCount + ")" : "");
                color = selected ? (darkTheme ? 0xFF86EFAC : 0xFF15803D) : (cartCount > 0 ? (darkTheme ? 0xFF4ADE80 : 0xFF16A34A) : textMuted);
            } else {
                label = Component.translatable("category.roadside_market.orders").getString();
                color = selected ? (darkTheme ? 0xFFC4B5FD : 0xFF6D28D9) : textMuted;
            }
            gui.text(this.font, label, sbX + 8, ry + (SIDEBAR_ROW_H - 8) / 2, color, false);
        }

        // Sidebar footer: current day and found count
        int fy = sbY + sbH - 28;
        gui.centeredText(this.font, Component.translatable("screen.roadside_market.day", data.currentDay()).getString(),
                sbX + SIDEBAR_W / 2, fy, textMuted);
        gui.centeredText(this.font, Component.translatable("screen.roadside_market.found", filteredOffers.size()).getString(),
                sbX + SIDEBAR_W / 2, fy + 11, textMuted);

        // Main Content Area
        int mainX = sbX + SIDEBAR_W + 8;
        int mainW = left + PANEL_W - 8 - mainX;
        int bannerY = sbY;

        // Gradient Promo Banner (Blue -> Emerald) with shimmer sweep and pulsing badge
        gui.enableScissor(mainX, bannerY, mainX + mainW, bannerY + BANNER_H);
        gui.fillGradient(mainX, bannerY, mainX + mainW, bannerY + BANNER_H, 0xFF1E3A8A, 0xFF047857);
        long shimmerPeriod = 2400L;
        float shimmerPhase = (now % shimmerPeriod) / (float) shimmerPeriod;
        int sweepX = mainX - 70 + (int) (shimmerPhase * (mainW + 140));
        gui.fill(sweepX, bannerY, sweepX + 30, bannerY + BANNER_H, 0x14FFFFFF);
        gui.fill(sweepX + 10, bannerY, sweepX + 18, bannerY + BANNER_H, 0x1FFFFFFF);
        float badgePulse = 0.5f + 0.5f * (float) Math.sin(now / 240.0);
        String badgeText = Component.translatable("screen.roadside_market.promo_badge").getString();
        int badgeTextW = this.font.width(badgeText);
        int badgeW = Math.max(66, badgeTextW + 12);
        gui.fill(mainX + 8, bannerY + 5, mainX + 8 + badgeW, bannerY + 17, lerpColor(0xFFFACC15, 0xFFFEF08A, badgePulse * 0.7f));
        gui.text(this.font, badgeText, mainX + 8 + (badgeW - badgeTextW) / 2, bannerY + 7, 0xFF0F172A, false);
        gui.disableScissor();
        String dealText = buildDealBanner();
        gui.text(this.font, dealText, mainX + 8, bannerY + 22, 0xFFFFFFFF, false);

        int gridY = bannerY + BANNER_H + 8;
        if (showCartTab) {
            renderCart(gui, mainX, gridY, mainW, mouseX, mouseY, cardBg, cardBorder, previewBg, textPrimary, textMuted);
        } else if (showOrdersTab) {
            renderOrdersList(gui, mainX, gridY, mainW, mouseX, mouseY, now, dt);
        } else {
            renderProductGrid(gui, mainX, gridY, mainW, mouseX, mouseY, cardBg, cardBorder, previewBg, textPrimary, now, dt);
        }

        // Modal item detail / quantity popup
        if (buyPopupRow != null) {
            gui.fill(left, top, left + PANEL_W, top + PANEL_H, 0x88000000);
            renderBuyPopup(gui, mouseX, mouseY, now, cardBg, previewBg, textPrimary, textMuted);
        }

        gui.pose().popMatrix();

        // Animated bottom-right purchase toast notification
        renderToast(gui);
    }

    private void renderToast(GuiGraphicsExtractor gui) {
        if (toastAtMs == 0L || toastText.isEmpty()) return;
        long age = System.currentTimeMillis() - toastAtMs;
        long duration = 2600L;
        if (age > duration) {
            toastAtMs = 0L;
            return;
        }
        float slideIn = Math.min(1.0f, age / 180.0f);
        float slideOut = age > duration - 220L ? Math.max(0.0f, (duration - age) / 220.0f) : 1.0f;
        float vis = Math.min(slideIn, slideOut);

        int tw = Math.max(150, this.font.width(toastText) + 24);
        int th = 28;
        int tx = this.width - tw - 12 + (int) ((1.0f - vis) * (tw + 20));
        int ty = this.height - th - 14;

        gui.fill(tx - 1, ty - 1, tx + tw + 1, ty + th + 1, toastColor);
        gui.fill(tx, ty, tx + tw, ty + th, 0xFF181A1F);
        gui.fill(tx, ty, tx + 4, ty + th, toastColor);
        gui.text(this.font, toastText, tx + 10, ty + 9, 0xFFFFFFFF, false);

        // Shrinking progress bar
        float rem = 1.0f - (float) age / (float) duration;
        gui.fill(tx, ty + th - 2, tx + (int) (tw * rem), ty + th, toastColor);
    }

    private String buildDealBanner() {
        Optional<MarketOffer> deal = MarketCatalog.findById(data.dailyDealBuyId());
        if (deal.isEmpty()) {
            return Component.translatable("screen.roadside_market.daily_deal_none").getString();
        }
        String buyName = deal.get().createClientPreviewStack().getHoverName().getString();
        return Component.translatable("screen.roadside_market.daily_deal_banner", buyName).getString();
    }

    private void renderProductGrid(GuiGraphicsExtractor gui, int gridX, int gridY, int mainW, int mouseX, int mouseY,
                                   int cardBg, int cardBorder, int previewBg, int textPrimary, long now, float dt) {
        int rowPitch = CARD_H + CARD_GAP;
        int gridH = ROWS * CARD_H + (ROWS - 1) * CARD_GAP;
        int scrollPx = Math.round(scrollAnim * rowPitch);

        // Determine hovered card from animated geometry
        String newHovered = null;
        if (buyPopupRow == null && mouseX >= gridX && mouseX <= gridX + mainW && mouseY >= gridY && mouseY <= gridY + gridH) {
            int col = (mouseX - gridX) / (CARD_W + CARD_GAP);
            int colOff = mouseX - gridX - col * (CARD_W + CARD_GAP);
            int yCont = mouseY - gridY + scrollPx;
            int rowIdx = yCont / rowPitch;
            int rowOff = yCont - rowIdx * rowPitch;
            if (col >= 0 && col < COLS && colOff <= CARD_W && rowIdx >= 0 && rowOff <= CARD_H) {
                int idx = rowIdx * COLS + col;
                if (idx >= 0 && idx < filteredOffers.size()) {
                    newHovered = filteredOffers.get(idx).offer().id();
                }
            }
        }

        // Smooth hover lift animation per card
        float liftK = 1f - (float) Math.exp(-dt / 55.0);
        Iterator<Map.Entry<String, Float>> lit = liftAnim.entrySet().iterator();
        while (lit.hasNext()) {
            Map.Entry<String, Float> e = lit.next();
            float target = e.getKey().equals(newHovered) ? 1f : 0f;
            float cur = e.getValue() + (target - e.getValue()) * liftK;
            if (target == 0f && cur < 0.02f) {
                lit.remove();
                continue;
            }
            e.setValue(cur);
        }
        if (newHovered != null && !liftAnim.containsKey(newHovered)) {
            liftAnim.put(newHovered, 0.02f);
        }

        gui.enableScissor(gridX, gridY, gridX + mainW, gridY + gridH);
        ItemStack hoveredStack = null;
        int count = filteredOffers.size();
        for (int i = 0; i < count; i++) {
            int col = i % COLS;
            int rowIdx = i / COLS;
            int cx = gridX + col * (CARD_W + CARD_GAP);
            int cy = gridY + rowIdx * rowPitch - scrollPx;
            if (cy + CARD_H < gridY || cy > gridY + gridH) {
                continue;
            }

            OfferRow row = filteredOffers.get(i);
            float lift = liftAnim.getOrDefault(row.offer().id(), 0f);
            float enter = clamp01((now - categoryChangedAtMs - i * 12f) / 200f);
            float enterEase = 1f - (float) Math.pow(1f - enter, 3);
            int drawY = cy - Math.round(lift * 3f) + Math.round((1f - enterEase) * 10f);
            boolean cardHover = lift > 0.05f;

            // Product card with animated hover lift + glow
            if (cardHover) {
                gui.outline(cx - 2, drawY - 2, CARD_W + 4, CARD_H + 4, 0x4038BDF8);
            }
            gui.fill(cx - 1, drawY - 1, cx + CARD_W + 1, drawY + CARD_H + 1,
                    cardHover ? lerpColor(cardBorder, 0xFF38BDF8, Math.min(1f, lift * 1.25f)) : cardBorder);
            gui.fill(cx, drawY, cx + CARD_W, drawY + CARD_H, cardBg);

            // Item preview box
            gui.fill(cx + 6, drawY + 6, cx + CARD_W - 6, drawY + 38, previewBg);
            int ix = cx + CARD_W / 2 - 8;
            int iy = drawY + 14;
            gui.item(row.preview(), ix, iy);
            gui.itemDecorations(this.font, row.preview(), ix, iy);
            if (buyPopupRow == null && mouseX >= ix && mouseX <= ix + 16 && mouseY >= iy && mouseY <= iy + 16) {
                hoveredStack = row.preview();
            }

            // Animated discount badges
            if (row.isDealBuy()) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(now / 170.0);
                gui.fill(cx + 8, drawY + 8, cx + 34, drawY + 18, lerpColor(0xFFEF4444, 0xFFFB7185, pulse));
                gui.centeredText(this.font, "-30%", cx + 21, drawY + 9, 0xFFFFFFFF);
            } else if (row.isDealSell()) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(now / 170.0);
                gui.fill(cx + 8, drawY + 8, cx + 34, drawY + 18, lerpColor(0xFF10B981, 0xFF34D399, pulse));
                gui.centeredText(this.font, "+50%", cx + 21, drawY + 9, 0xFFFFFFFF);
            }

            // Item title (truncated cleanly)
            String name = row.preview().getHoverName().getString();
            if (this.font.width(name) > CARD_W - 12) {
                name = this.font.plainSubstrByWidth(name, CARD_W - 18) + "..";
            }
            gui.text(this.font, name, cx + 6, drawY + 42, textPrimary, false);

            // Price & Action button
            if (row.cooldownDays() > 0) {
                gui.text(this.font, Component.translatable("screen.roadside_market.days_short", row.cooldownDays()).getString(),
                        cx + 6, drawY + 62, 0xFFEF4444, false);
            } else if (sellPrimary(row)) {
                gui.text(this.font, "+" + row.sellPrice() + "C", cx + 6, drawY + 63, 0xFF10B981, false);
                if (data.canTrade()) {
                    drawChip(gui, cx + CARD_W - 48, drawY + 59, 42, 18,
                            Component.translatable("screen.roadside_market.btn_sell").getString(), 0xFF0284C7, mouseX, mouseY);
                }
            } else if (row.buyPrice() > 0) {
                gui.text(this.font, row.buyPrice() + "C", cx + 6, drawY + 63, row.isDealBuy() ? 0xFFEF4444 : textPrimary, false);
                if (data.canTrade()) {
                    drawChip(gui, cx + CARD_W - 48, drawY + 59, 42, 18,
                            Component.translatable("screen.roadside_market.btn_buy").getString(), 0xFF16A34A, mouseX, mouseY);
                }
            } else if (row.sellPrice() > 0) {
                gui.text(this.font, "+" + row.sellPrice() + "C", cx + 6, drawY + 63, 0xFF10B981, false);
                if (data.canTrade()) {
                    drawChip(gui, cx + CARD_W - 48, drawY + 59, 42, 18,
                            Component.translatable("screen.roadside_market.btn_sell").getString(), 0xFF0284C7, mouseX, mouseY);
                }
            }
        }
        gui.disableScissor();

        if (hoveredStack != null) {
            gui.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    private void renderOrdersList(GuiGraphicsExtractor gui, int mainX, int gridY, int mainW, int mouseX, int mouseY, long now, float dt) {
        List<MarketPayloads.OrderInfo> orders = data.orders();
        if (orders.isEmpty()) {
            gui.fill(mainX, gridY, mainX + mainW, gridY + 120, darkTheme ? 0xFF1E293B : 0xFFFFFFFF);
            gui.centeredText(this.font, Component.translatable("screen.roadside_market.no_orders"),
                    mainX + mainW / 2, gridY + 55, darkTheme ? 0xFF94A3B8 : 0xFF64748B);
            return;
        }
        int scrollPx = Math.round(scrollAnim * 30f);
        gui.enableScissor(mainX, gridY, mainX + mainW, gridY + ORDERS_VISIBLE * 30);
        for (int i = 0; i < orders.size(); i++) {
            int ry = gridY + i * 30 - scrollPx;
            if (ry + 26 < gridY || ry > gridY + ORDERS_VISIBLE * 30) {
                continue;
            }
            MarketPayloads.OrderInfo o = orders.get(i);
            boolean rowHover = mouseX >= mainX && mouseX <= mainX + mainW && mouseY >= ry && mouseY <= ry + 26;
            int rowBg = darkTheme ? 0xFF1E293B : 0xFFFFFFFF;
            gui.fill(mainX, ry, mainX + mainW, ry + 26, rowBg);
            if (rowHover) {
                gui.fill(mainX, ry, mainX + mainW, ry + 26, darkTheme ? 0xFF334155 : 0xFFF1F5F9);
            }
            Optional<MarketOffer> offerOpt = MarketCatalog.findById(o.offerId());
            if (offerOpt.isPresent()) {
                ItemStack stack = offerOpt.get().createClientPreviewStack();
                gui.item(stack, mainX + 6, ry + 5);
                gui.text(this.font, "#" + o.orderId() + " " + stack.getHoverName().getString() + " x" + o.quantity(),
                        mainX + 26, ry + 9, darkTheme ? 0xFFF8FAFC : 0xFF0F172A, false);
            }
            if (o.ready() && data.canTrade()) {
                drawChip(gui, mainX + mainW - 64, ry + 4, 58, 18,
                        Component.translatable("screen.roadside_market.btn_claim").getString(), 0xFF16A34A, mouseX, mouseY);
            }
        }
        gui.disableScissor();
    }

    private boolean sellOnly(OfferRow row) {
        return row.buyPrice() <= 0 && row.sellPrice() > 0;
    }

    private boolean sellPrimary(OfferRow row) {
        return row.offer().category() == MarketCategory.SELL_SURPLUS && row.sellPrice() > 0;
    }

    private int ownedPieces(MarketOffer offer) {
        if (this.minecraft == null || this.minecraft.player == null) return 0;
        return CurrencyHelper.countMatchingItems(this.minecraft.player, offer.item());
    }

    private int popupMaxQty() {
        if (buyPopupRow == null) return 1;
        MarketOffer offer = buyPopupRow.offer();
        int bundle = Math.max(1, offer.count());
        if (sellOnly(buyPopupRow)) {
            return Math.max(1, Math.min(64 * bundle, ownedPieces(offer)));
        }
        if (offer.effectiveCooldownDays() > 0) return bundle;
        return 64 * bundle;
    }

    private int popupBuyCost(OfferRow row, int pieces) {
        int bundle = Math.max(1, row.offer().count());
        return (int) (((long) pieces * row.buyPrice() + bundle - 1) / bundle);
    }

    private int popupSellEarn(OfferRow row, int pieces) {
        int bundle = Math.max(1, row.offer().count());
        return (int) (((long) pieces * row.sellPrice()) / bundle);
    }

    private void openBuyPopup(OfferRow row) {
        this.buyPopupRow = row;
        this.buyPopupQty = 1;
        this.buyPopupOpenedAtMs = System.currentTimeMillis();
        this.buyQtyAtMs = this.buyPopupOpenedAtMs;
        this.liftAnim.clear();
    }

    private void closeBuyPopup() {
        this.buyPopupRow = null;
    }

    private void setBuyQty(int value) {
        if (buyPopupRow == null) return;
        int clamped = Math.max(1, Math.min(popupMaxQty(), value));
        if (clamped != buyPopupQty) {
            buyPopupQty = clamped;
            buyQtyAtMs = System.currentTimeMillis();
        }
    }

    private void adjustBuyQty(int delta) {
        if (buyPopupRow == null) return;
        setBuyQty(buyPopupQty + delta);
    }

    private void showToast(String text, int color) {
        this.toastText = text;
        this.toastColor = color;
        this.toastAtMs = System.currentTimeMillis();
    }

    private void confirmSell() {
        OfferRow row = buyPopupRow;
        if (row == null) return;
        if (!data.canTrade()) {
            closeBuyPopup();
            showToast(Component.translatable("message.roadside_market.browse_only").getString(), 0xFFDC2626);
            return;
        }
        int qty = buyPopupQty;
        int earn = popupSellEarn(row, qty);
        if (ownedPieces(row.offer()) < qty) {
            showToast(Component.translatable("message.roadside_market.not_enough_items", qty).getString(), 0xFFDC2626);
            return;
        }
        if (earn <= 0) return;
        closeBuyPopup();
        sendAction(MarketNetworking.ACTION_SELL, row.offer().id(), qty);
    }

    private void confirmBuy() {
        OfferRow row = buyPopupRow;
        if (row == null) return;
        if (!data.canTrade()) {
            closeBuyPopup();
            showToast(Component.translatable("message.roadside_market.browse_only").getString(), 0xFFDC2626);
            return;
        }
        if (sellOnly(row)) {
            confirmSell();
            return;
        }
        if (row.cooldownDays() > 0 || row.buyPrice() <= 0) return;
        int total = popupBuyCost(row, buyPopupQty);
        if (total > liveCoins()) {
            showToast(Component.translatable("message.roadside_market.not_enough_coins", total).getString(), 0xFFDC2626);
            return;
        }
        int qty = buyPopupQty;
        closeBuyPopup();
        sendAction(MarketNetworking.ACTION_BUY, row.offer().id(), qty);
    }

    private boolean canAddToCart(OfferRow row) {
        return data.canTrade() && !"phone".equals(data.sourceKey())
                && row.buyPrice() > 0 && row.cooldownDays() == 0 && row.offer().effectiveCooldownDays() == 0;
    }

    private void addToCartFromDetail() {
        OfferRow row = buyPopupRow;
        if (row == null || !canAddToCart(row)) return;
        int maxQty = 64 * Math.max(1, row.offer().count());
        int qty = Math.max(1, Math.min(maxQty, buyPopupQty));
        int merged = Math.min(maxQty, CART.getOrDefault(row.offer().id(), 0) + qty);
        CART.put(row.offer().id(), merged);
        closeBuyPopup();
        showToast(Component.translatable("screen.roadside_market.cart_added",
                row.preview().getHoverName().getString(), qty).getString(), 0xFF0284C7);
    }

    private int cartCount() {
        int n = 0;
        for (int q : CART.values()) n += q;
        return n;
    }

    private int cartUnitPrice(MarketOffer offer) {
        return offer.effectiveBuyPrice(data.dailyDealBuyId(), data.hasVipCard());
    }

    private int cartLineCost(MarketOffer offer, int pieces) {
        int bundle = Math.max(1, offer.count());
        return (int) (((long) pieces * cartUnitPrice(offer) + bundle - 1) / bundle);
    }

    private int cartTotalValue() {
        int total = 0;
        for (Map.Entry<String, Integer> e : CART.entrySet()) {
            Optional<MarketOffer> opt = MarketCatalog.findById(e.getKey());
            if (opt.isPresent()) {
                total += cartLineCost(opt.get(), e.getValue());
            }
        }
        return total;
    }

    private List<Map.Entry<String, Integer>> cartLines() {
        return new ArrayList<>(CART.entrySet());
    }

    private void changeCartQty(String offerId, int delta) {
        Integer cur = CART.get(offerId);
        if (cur == null) return;
        int maxQty = MarketCatalog.findById(offerId).map(o -> 64 * Math.max(1, o.count())).orElse(64);
        int next = Math.max(0, Math.min(maxQty, cur + delta));
        if (next <= 0) {
            CART.remove(offerId);
        } else {
            CART.put(offerId, next);
        }
    }

    private void checkoutCart() {
        if (!data.canTrade() || CART.isEmpty()) return;
        if ("phone".equals(data.sourceKey())) {
            showToast(Component.translatable("message.roadside_market.phone_orders_only").getString(), 0xFFDC2626);
            return;
        }
        List<MarketPayloads.CartLine> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> e : CART.entrySet()) {
            lines.add(new MarketPayloads.CartLine(e.getKey(), e.getValue()));
        }
        checkoutPending = true;
        ClientPlayNetworking.send(new MarketPayloads.CartCheckoutPayload(lines, data.canTrade(), data.sourceKey()));
    }

    private List<String> buildDescriptionLines(OfferRow row) {
        List<String> lines = new ArrayList<>();
        try {
            if (this.minecraft != null && this.minecraft.player != null && this.minecraft.level != null) {
                String hoverName = row.preview().getHoverName().getString();
                List<Component> tip = row.preview().getTooltipLines(
                        Item.TooltipContext.of(this.minecraft.level), this.minecraft.player, TooltipFlag.NORMAL);
                for (Component c : tip) {
                    String s = c.getString();
                    if (s == null || s.isBlank() || s.equals(hoverName)) continue;
                    lines.add(s);
                    if (lines.size() >= 3) break;
                }
            }
        } catch (Exception ignored) {
        }
        MarketOffer offer = row.offer();
        boolean sellOnlyRow = sellOnly(row);
        boolean sellRow = sellOnlyRow || sellPrimary(row);
        if (offer.count() > 1 && !sellRow) {
            lines.add(Component.translatable("screen.roadside_market.detail_split", offer.count()).getString());
        }
        if (offer.effectiveCooldownDays() > 0) {
            lines.add(Component.translatable("screen.roadside_market.limit_days", offer.effectiveCooldownDays()).getString());
        }
        if (sellRow) {
            if (offer.count() > 1) {
                lines.add(Component.translatable("screen.roadside_market.sell_unit_multi", row.sellPrice(), offer.count()).getString());
            } else if (sellOnlyRow) {
                lines.add(Component.translatable("screen.roadside_market.detail_sell_only", row.sellPrice()).getString());
            } else {
                lines.add(Component.translatable("screen.roadside_market.sell_tag", row.sellPrice()).getString());
            }
            lines.add(Component.translatable("screen.roadside_market.detail_owned", ownedPieces(offer)).getString());
        }
        if (!sellOnlyRow) {
            if ("phone".equals(data.sourceKey())) {
                lines.add(Component.translatable("screen.roadside_market.detail_phone").getString());
            } else if (canAddToCart(row)) {
                lines.add(Component.translatable("screen.roadside_market.detail_cart_ok").getString());
            }
        }
        return lines.size() > 5 ? new ArrayList<>(lines.subList(0, 5)) : lines;
    }

    private String fitText(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) return text;
        return this.font.plainSubstrByWidth(text, maxWidth - this.font.width("..")) + "..";
    }

    private void renderBuyPopup(GuiGraphicsExtractor gui, int mouseX, int mouseY, long now,
                                int cardBg, int previewBg, int textPrimary, int textMuted) {
        OfferRow row = buyPopupRow;
        if (row == null) return;
        float t = clamp01((now - buyPopupOpenedAtMs) / 140f);
        int slide = Math.round((1f - (1f - (float) Math.pow(1f - t, 3))) * 8f);
        int px = left + (PANEL_W - POPUP_W) / 2;
        int py = top + (PANEL_H - POPUP_H) / 2 + slide;

        // Popup frame
        gui.fill(px - 2, py - 2, px + POPUP_W + 2, py + POPUP_H + 2, 0x55101828);
        gui.outline(px - 1, py - 1, POPUP_W + 2, POPUP_H + 2, 0xFF16A34A);
        gui.fill(px, py, px + POPUP_W, py + POPUP_H, cardBg);
        gui.fill(px, py, px + POPUP_W, py + 20, 0xFF181A1F);
        gui.centeredText(this.font, Component.translatable("screen.roadside_market.detail_title").getString(),
                px + POPUP_W / 2, py + 6, 0xFFFFFFFF);
        drawChip(gui, px + POPUP_W - 20, py + 2, 16, 16, "X", 0xFFDC2626, mouseX, mouseY);

        // Big item preview
        gui.fill(px + 12, py + 26, px + 52, py + 66, previewBg);
        gui.outline(px + 12, py + 26, 40, 40, darkTheme ? 0xFF334155 : 0xFFE2E8F0);
        gui.pose().pushMatrix();
        gui.pose().translate(px + 18.0f, py + 32.0f);
        gui.pose().scale(2.0f, 2.0f);
        gui.item(row.preview(), 0, 0);
        gui.pose().popMatrix();

        // Name, category, price
        gui.text(this.font, fitText(row.preview().getHoverName().getString(), POPUP_W - 96), px + 60, py + 28, textPrimary, false);
        gui.text(this.font, fitText(Component.translatable(row.offer().category().translationKey()).getString(), POPUP_W - 96),
                px + 60, py + 40, textMuted, false);
        String priceLine = sellOnly(row)
                ? (row.offer().count() > 1
                ? Component.translatable("screen.roadside_market.sell_unit_multi", row.sellPrice(), row.offer().count()).getString()
                : Component.translatable("screen.roadside_market.sell_tag", row.sellPrice()).getString())
                : (row.offer().count() > 1
                ? Component.translatable("screen.roadside_market.buy_unit_multi", row.buyPrice(), row.offer().count()).getString()
                : Component.translatable("screen.roadside_market.price_tag", row.buyPrice()).getString());
        gui.text(this.font, fitText(priceLine, POPUP_W - 96), px + 60, py + 52,
                row.isDealBuy() ? 0xFFEF4444 : (sellOnly(row) ? 0xFF0284C7 : textPrimary), false);

        // Description lines
        int dy = py + 74;
        for (String line : buildDescriptionLines(row)) {
            gui.text(this.font, fitText(line, POPUP_W - 24), px + 12, dy, textMuted, false);
            dy += 11;
        }

        // Quantity selector
        int rowY = py + 130;
        int mxq = popupMaxQty();
        drawButton(gui, px + 104, rowY, 22, 20, "-", 0xFF334155, buyPopupQty > 1, mouseX, mouseY);
        drawButton(gui, px + 194, rowY, 22, 20, "+", 0xFF334155, buyPopupQty < mxq, mouseX, mouseY);
        float flash = Math.max(0f, 1f - (now - buyQtyAtMs) / 240f);
        String qtyLabel = Component.translatable("screen.roadside_market.qty_pcs", buyPopupQty).getString();
        gui.centeredText(this.font, fitText(qtyLabel, 64), px + 160, rowY + 6, lerpColor(textPrimary, 0xFF16A34A, flash));

        // Preset chips
        int chipY = py + 156;
        int[] presets = {1, 8, 64};
        int[] widths = {34, 34, 40};
        int cx = px + 69;
        for (int i = 0; i < presets.length; i++) {
            int p = presets[i];
            boolean enabled = p <= mxq;
            boolean sel = buyPopupQty == p;
            drawButton(gui, cx, chipY, widths[i], 16, String.valueOf(p),
                    sel ? 0xFF0284C7 : 0xFF475569, enabled, mouseX, mouseY);
            cx += widths[i] + 6;
        }
        boolean maxSel = buyPopupQty == mxq && mxq != 1 && mxq != 8 && mxq != 64;
        drawButton(gui, cx, chipY, 56, 16, Component.translatable("screen.roadside_market.buy_max").getString(),
                maxSel ? 0xFF0284C7 : 0xFF475569, true, mouseX, mouseY);

        // Total line
        int buyTotal = popupBuyCost(row, buyPopupQty);
        int sellTotal = popupSellEarn(row, buyPopupQty);
        boolean affordable = buyTotal <= liveCoins();
        int total;
        String totalText;
        int totalColor;
        if (sellOnly(row)) {
            total = sellTotal;
            totalText = Component.translatable("screen.roadside_market.sell_tag", total).getString();
            totalColor = total > 0 ? 0xFF0284C7 : 0xFFEF4444;
        } else if (sellPrimary(row)) {
            totalText = Component.translatable("screen.roadside_market.buy_total_sell", buyTotal, sellTotal).getString();
            totalColor = affordable ? 0xFF16A34A : 0xFFEF4444;
        } else {
            total = buyTotal;
            totalText = Component.translatable("screen.roadside_market.buy_total", total).getString();
            totalColor = affordable ? 0xFF16A34A : 0xFFEF4444;
        }
        gui.centeredText(this.font, totalText, px + POPUP_W / 2, py + 178, totalColor);

        // Action buttons
        int btnY = py + 200;
        if (sellOnly(row)) {
            drawButton(gui, px + 14, btnY, 92, 24, Component.translatable("screen.roadside_market.detail_sell").getString(),
                    0xFF0284C7, data.canTrade() && !"phone".equals(data.sourceKey())
                            && ownedPieces(row.offer()) >= buyPopupQty && sellTotal > 0, mouseX, mouseY);
            drawButton(gui, px + 114, btnY, 92, 24, Component.translatable("screen.roadside_market.detail_add_cart").getString(),
                    0xFF0EA5E9, false, mouseX, mouseY);
            drawButton(gui, px + 214, btnY, 92, 24, Component.translatable("screen.roadside_market.detail_close").getString(),
                    0xFF475569, true, mouseX, mouseY);
        } else if (sellPrimary(row)) {
            boolean canBuy = data.canTrade() && row.cooldownDays() == 0 && row.buyPrice() > 0 && affordable;
            boolean canSell = data.canTrade() && !"phone".equals(data.sourceKey())
                    && ownedPieces(row.offer()) >= buyPopupQty && sellTotal > 0;
            drawButton(gui, px + 11, btnY, 70, 24, Component.translatable("screen.roadside_market.buy_confirm").getString(),
                    0xFF16A34A, canBuy, mouseX, mouseY);
            drawButton(gui, px + 87, btnY, 70, 24, Component.translatable("screen.roadside_market.detail_sell").getString(),
                    0xFF0284C7, canSell, mouseX, mouseY);
            drawButton(gui, px + 163, btnY, 70, 24, Component.translatable("screen.roadside_market.detail_add_cart").getString(),
                    0xFF0EA5E9, canAddToCart(row), mouseX, mouseY);
            drawButton(gui, px + 239, btnY, 70, 24, Component.translatable("screen.roadside_market.detail_close").getString(),
                    0xFF475569, true, mouseX, mouseY);
        } else {
            boolean canBuy = data.canTrade() && row.cooldownDays() == 0 && row.buyPrice() > 0 && affordable;
            drawButton(gui, px + 14, btnY, 92, 24, Component.translatable("screen.roadside_market.buy_confirm").getString(),
                    0xFF16A34A, canBuy, mouseX, mouseY);
            drawButton(gui, px + 114, btnY, 92, 24, Component.translatable("screen.roadside_market.detail_add_cart").getString(),
                    0xFF0284C7, canAddToCart(row), mouseX, mouseY);
            drawButton(gui, px + 214, btnY, 92, 24, Component.translatable("screen.roadside_market.detail_close").getString(),
                    0xFF475569, true, mouseX, mouseY);
        }
    }

    private void renderCart(GuiGraphicsExtractor gui, int mainX, int gridY, int mainW, int mouseX, int mouseY,
                            int cardBg, int cardBorder, int previewBg, int textPrimary, int textMuted) {
        int gridH = ROWS * CARD_H + (ROWS - 1) * CARD_GAP;
        gui.fill(mainX, gridY, mainX + mainW, gridY + gridH, cardBg);
        gui.outline(mainX, gridY, mainW, gridH, cardBorder);
        List<Map.Entry<String, Integer>> lines = cartLines();
        if (lines.isEmpty()) {
            gui.centeredText(this.font, Component.translatable("screen.roadside_market.cart_empty").getString(),
                    mainX + mainW / 2, gridY + gridH / 2 - 4, textMuted);
            return;
        }
        int maxScroll = Math.max(0, lines.size() - CART_VISIBLE);
        if (scrollRow > maxScroll) {
            scrollRow = maxScroll;
            scrollAnim = maxScroll;
        }
        int listH = CART_VISIBLE * CART_ROW_H;
        int scrollPx = Math.round(scrollAnim * CART_ROW_H);
        gui.enableScissor(mainX, gridY, mainX + mainW, gridY + listH);
        for (int i = 0; i < lines.size(); i++) {
            int ry = gridY + i * CART_ROW_H - scrollPx;
            if (ry + CART_ROW_H < gridY || ry > gridY + listH) continue;
            Map.Entry<String, Integer> e = lines.get(i);
            Optional<MarketOffer> opt = MarketCatalog.findById(e.getKey());
            if (opt.isEmpty()) continue;
            MarketOffer offer = opt.get();
            ItemStack preview = offer.createClientPreviewStack();
            int qty = e.getValue();
            int unit = cartUnitPrice(offer);
            int lineTotal = cartLineCost(offer, qty);
            gui.fill(mainX + 2, ry + 1, mainX + mainW - 2, ry + CART_ROW_H - 2, previewBg);
            gui.item(preview, mainX + 8, ry + 8);
            gui.itemDecorations(this.font, preview, mainX + 8, ry + 8);
            String name = fitText(preview.getHoverName().getString(), mainW - 250);
            gui.text(this.font, name, mainX + 30, ry + 5, textPrimary, false);
            String unitText = offer.count() > 1
                    ? Component.translatable("screen.roadside_market.buy_unit_multi", unit, offer.count()).getString()
                    : Component.translatable("screen.roadside_market.price_tag", unit).getString();
            gui.text(this.font, fitText(unitText, mainW - 250), mainX + 30, ry + 19, textMuted, false);

            int minusX = mainX + mainW - 118;
            int plusX = mainX + mainW - 62;
            int qtyCx = mainX + mainW - 90;
            int delX = mainX + mainW - 38;
            int ctrlY = ry + 8;
            String lineTotalStr = lineTotal + "C";
            int lineTotalColor = lineTotal <= liveCoins() ? textPrimary : 0xFFEF4444;
            gui.text(this.font, lineTotalStr, minusX - 10 - this.font.width(lineTotalStr), ry + 13, lineTotalColor, false);
            drawButton(gui, minusX, ctrlY, 18, 18, "-", 0xFF475569, true, mouseX, mouseY);
            gui.centeredText(this.font, "x" + qty, qtyCx, ry + 13, textPrimary);
            drawButton(gui, plusX, ctrlY, 18, 18, "+", 0xFF475569, qty < 64 * Math.max(1, offer.count()), mouseX, mouseY);
            drawButton(gui, delX, ctrlY, 18, 18, "X", 0xFFDC2626, true, mouseX, mouseY);
        }
        gui.disableScissor();

        int fy = gridY + gridH - 34;
        gui.fill(mainX + 2, fy, mainX + mainW - 2, gridY + gridH - 2, 0xFF181A1F);
        int total = cartTotalValue();
        boolean afford = total <= liveCoins();
        gui.text(this.font, Component.translatable("screen.roadside_market.cart_total", total).getString(),
                mainX + 10, fy + 12, afford ? 0xFF4ADE80 : 0xFFF87171, false);
        drawButton(gui, mainX + mainW - 208, fy + 7, 96, 20,
                Component.translatable("screen.roadside_market.cart_clear").getString(), 0xFF475569, true, mouseX, mouseY);
        drawButton(gui, mainX + mainW - 106, fy + 7, 100, 20,
                Component.translatable("screen.roadside_market.cart_checkout").getString(),
                0xFF16A34A, data.canTrade() && afford, mouseX, mouseY);
    }

    private void handlePopupClick(MouseButtonEvent event) {
        double mx = event.x();
        double my = event.y();
        int px = left + (PANEL_W - POPUP_W) / 2;
        int py = top + (PANEL_H - POPUP_H) / 2;
        if (mx < px || mx > px + POPUP_W || my < py || my > py + POPUP_H) {
            closeBuyPopup();
            return;
        }
        if (hit(mx, my, px + POPUP_W - 20, py + 2, 16, 16)) {
            closeBuyPopup();
            return;
        }
        int step = event.hasShiftDown() ? 8 : 1;

        int rowY = py + 130;
        if (hit(mx, my, px + 104, rowY, 22, 20)) {
            adjustBuyQty(-step);
            return;
        }
        if (hit(mx, my, px + 194, rowY, 22, 20)) {
            adjustBuyQty(step);
            return;
        }

        int mxq = popupMaxQty();
        int chipY = py + 156;
        int[] presets = {1, 8, 64};
        int[] widths = {34, 34, 40};
        int cx = px + 69;
        for (int i = 0; i < presets.length; i++) {
            if (hit(mx, my, cx, chipY, widths[i], 16)) {
                if (presets[i] <= mxq) {
                    setBuyQty(presets[i]);
                }
                return;
            }
            cx += widths[i] + 6;
        }
        if (hit(mx, my, cx, chipY, 56, 16)) {
            setBuyQty(mxq);
            return;
        }

        int btnY = py + 200;
        OfferRow row = buyPopupRow;
        if (row == null) return;
        if (sellOnly(row)) {
            if (hit(mx, my, px + 14, btnY, 92, 24)) {
                confirmSell();
                return;
            }
            if (hit(mx, my, px + 114, btnY, 92, 24)) {
                addToCartFromDetail();
                return;
            }
            if (hit(mx, my, px + 214, btnY, 92, 24)) {
                closeBuyPopup();
            }
            return;
        }
        if (sellPrimary(row)) {
            if (hit(mx, my, px + 11, btnY, 70, 24)) {
                confirmBuy();
                return;
            }
            if (hit(mx, my, px + 87, btnY, 70, 24)) {
                confirmSell();
                return;
            }
            if (hit(mx, my, px + 163, btnY, 70, 24)) {
                addToCartFromDetail();
                return;
            }
            if (hit(mx, my, px + 239, btnY, 70, 24)) {
                closeBuyPopup();
            }
            return;
        }
        if (hit(mx, my, px + 14, btnY, 92, 24)) {
            confirmBuy();
            return;
        }
        if (hit(mx, my, px + 114, btnY, 92, 24)) {
            addToCartFromDetail();
            return;
        }
        if (hit(mx, my, px + 214, btnY, 92, 24)) {
            closeBuyPopup();
        }
    }

    private boolean handleCartClick(double mx, double my, int mainX, int gridY, int mainW) {
        int gridH = ROWS * CARD_H + (ROWS - 1) * CARD_GAP;
        List<Map.Entry<String, Integer>> lines = cartLines();
        int listH = CART_VISIBLE * CART_ROW_H;
        if (!lines.isEmpty() && my >= gridY && my < gridY + listH) {
            int scrollPx = Math.round(scrollAnim * CART_ROW_H);
            int idx = (int) ((my - gridY + scrollPx) / CART_ROW_H);
            if (idx >= 0 && idx < lines.size()) {
                String offerId = lines.get(idx).getKey();
                int ry = (int) Math.round(gridY + idx * CART_ROW_H - scrollPx);
                int ctrlY = ry + 8;
                if (hit(mx, my, mainX + mainW - 118, ctrlY, 18, 18)) {
                    changeCartQty(offerId, -1);
                    return true;
                }
                if (hit(mx, my, mainX + mainW - 62, ctrlY, 18, 18)) {
                    changeCartQty(offerId, 1);
                    return true;
                }
                if (hit(mx, my, mainX + mainW - 38, ctrlY, 18, 18)) {
                    CART.remove(offerId);
                    return true;
                }
            }
        }
        int fy = gridY + gridH - 34;
        if (hit(mx, my, mainX + mainW - 208, fy + 7, 96, 20)) {
            CART.clear();
            return true;
        }
        if (hit(mx, my, mainX + mainW - 106, fy + 7, 100, 20)) {
            checkoutCart();
            return true;
        }
        return false;
    }

    private void drawChip(GuiGraphicsExtractor gui, int x, int y, int w, int h, String label, int color, int mx, int my) {
        boolean hover = mx >= x && mx <= x + w && my >= y && my <= y + h;
        int drawY = hover ? y - 1 : y;
        int c = hover ? lighten(color, 0.18f) : color;
        gui.fill(x, drawY, x + w, drawY + h, c);
        if (hover) {
            gui.outline(x - 1, drawY - 1, w + 2, h + 2, 0xCCFFFFFF);
        }
        gui.centeredText(this.font, label, x + w / 2, drawY + (h - 8) / 2, 0xFFFFFFFF);
    }

    private void drawButton(GuiGraphicsExtractor gui, int x, int y, int w, int h, String label, int color,
                            boolean enabled, int mx, int my) {
        boolean hover = enabled && mx >= x && mx <= x + w && my >= y && my <= y + h;
        int drawY = hover ? y - 1 : y;
        int c = !enabled ? 0xFF94A3B8 : (hover ? lighten(color, 0.18f) : color);
        gui.fill(x, drawY, x + w, drawY + h, c);
        if (hover) {
            gui.outline(x - 1, drawY - 1, w + 2, h + 2, 0xCCFFFFFF);
        }
        gui.centeredText(this.font, label, x + w / 2, drawY + (h - 8) / 2, enabled ? 0xFFFFFFFF : 0xFF475569);
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int lerpColor(int a, int b, float t) {
        t = clamp01(t);
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int ca = (int) (aa + (ba - aa) * t);
        int cr = (int) (ar + (br - ar) * t);
        int cg = (int) (ag + (bg - ag) * t);
        int cb = (int) (ab + (bb - ab) * t);
        return (ca << 24) | (cr << 16) | (cg << 8) | cb;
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
        if (buyPopupRow != null) {
            if (event.button() == 1) {
                handlePopupClick(event);
            }
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != 1) {
            return false;
        }
        double mx = event.x();
        double my = event.y();

        // Close button
        if (mx >= left + PANEL_W - 22 && mx <= left + PANEL_W - 6 && my >= top + 6 && my <= top + 22) {
            onClose();
            return true;
        }

        // Theme toggle button
        int liveCoins = liveCoins();
        String balText = liveCoins + " " + Component.translatable("screen.roadside_market.coins").getString()
                + (data.hasVipCard() ? " [VIP]" : "");
        int balX = left + PANEL_W - 28 - (this.font.width(balText) + 14);
        if (mx >= balX - 24 && mx <= balX - 6 && my >= top + 6 && my <= top + 22) {
            darkTheme = !darkTheme;
            return true;
        }


        // Sidebar clicks
        int sbX = left + 8;
        int catY = top + HEADER_H + 14;
        if (mx >= sbX + 4 && mx <= sbX + SIDEBAR_W - 4) {
            MarketCategory[] cats = MarketCategory.values();
            for (MarketCategory cat : cats) {
                if (my >= catY && my <= catY + SIDEBAR_ROW_H) {
                    this.showOrdersTab = false;
                    this.showCartTab = false;
                    this.activeCategory = cat;
                    this.scrollRow = 0;
                    this.scrollAnim = 0f;
                    this.categoryChangedAtMs = System.currentTimeMillis();
                    rebuildFiltered();
                    return true;
                }
                catY += SIDEBAR_PITCH;
            }
            if (my >= catY && my <= catY + SIDEBAR_ROW_H) {
                this.showCartTab = true;
                this.showOrdersTab = false;
                this.scrollRow = 0;
                this.scrollAnim = 0f;
                return true;
            }
            catY += SIDEBAR_PITCH;
            if (my >= catY && my <= catY + SIDEBAR_ROW_H) {
                this.showCartTab = false;
                this.showOrdersTab = true;
                this.scrollRow = 0;
                this.scrollAnim = 0f;
                return true;
            }
        }

        int mainX = sbX + SIDEBAR_W + 8;
        int mainW = left + PANEL_W - 8 - mainX;
        int gridY = top + HEADER_H + 8 + BANNER_H + 8;
        int rowPitch = CARD_H + CARD_GAP;
        int gridH = ROWS * CARD_H + (ROWS - 1) * CARD_GAP;

        if (showCartTab) {
            return handleCartClick(mx, my, mainX, gridY, mainW);
        }

        if (showOrdersTab) {
            if (!data.canTrade()) {
                return false;
            }
            if (mx < mainX || mx > mainX + mainW || my < gridY || my > gridY + ORDERS_VISIBLE * 30) {
                return false;
            }
            List<MarketPayloads.OrderInfo> orders = data.orders();
            int scrollPx = Math.round(scrollAnim * 30f);
            for (int i = 0; i < orders.size(); i++) {
                int ry = gridY + i * 30 - scrollPx;
                if (ry + 26 < gridY || ry > gridY + ORDERS_VISIBLE * 30) {
                    continue;
                }
                MarketPayloads.OrderInfo o = orders.get(i);
                if (o.ready() && mx >= mainX + mainW - 64 && mx <= mainX + mainW - 6 && my >= ry + 4 && my <= ry + 22) {
                    sendAction(MarketNetworking.ACTION_CLAIM_READY, o.offerId(), 1);
                    return true;
                }
            }
            return false;
        }

        if (mx < mainX || mx > mainX + mainW || my < gridY || my > gridY + gridH) {
            return false;
        }
        int scrollPx = Math.round(scrollAnim * rowPitch);
        int col = (int) ((mx - mainX) / (CARD_W + CARD_GAP));
        int colOff = (int) (mx - mainX - col * (CARD_W + CARD_GAP));
        int yCont = (int) (my - gridY + scrollPx);
        int rowIdx = yCont / rowPitch;
        int rowOff = yCont - rowIdx * rowPitch;
        if (col < 0 || col >= COLS || colOff > CARD_W || rowIdx < 0 || rowOff > CARD_H) {
            return false;
        }
        int idx = rowIdx * COLS + col;
        if (idx >= filteredOffers.size()) {
            return false;
        }
        OfferRow row = filteredOffers.get(idx);
        int cx = mainX + col * (CARD_W + CARD_GAP);
        int cy = gridY + rowIdx * rowPitch - scrollPx;
        boolean sellChip = mx >= cx + CARD_W - 48 && mx <= cx + CARD_W - 6 && my >= cy + 59 && my <= cy + 77;
        if (sellChip && data.canTrade() && !"phone".equals(data.sourceKey())
                && row.cooldownDays() == 0 && (sellOnly(row) || sellPrimary(row))) {
            sendAction(MarketNetworking.ACTION_SELL, row.offer().id(), Math.max(1, row.offer().count()));
            return true;
        }
        openBuyPopup(row);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() || (minecraft != null && minecraft.options.keyInventory.matches(event) && (searchBox == null || !searchBox.isFocused()))) {
            onClose();
            return true;
        }
        if (buyPopupRow != null) {
            if (event.isEscape()) {
                closeBuyPopup();
            } else if (event.isConfirmation()) {
                confirmBuy();
            } else if (event.isLeft()) {
                adjustBuyQty(event.hasShiftDown() ? -8 : -1);
            } else if (event.isRight()) {
                adjustBuyQty(event.hasShiftDown() ? 8 : 1);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void sendAction(int type, String offerId, int qty) {
        ClientPlayNetworking.send(new MarketPayloads.MarketActionPayload(type, offerId, qty, data.canTrade(), data.sourceKey()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (buyPopupRow != null) {
            adjustBuyQty(scrollY > 0 ? 1 : -1);
            return true;
        }
        int totalRows;
        int visible;
        if (showCartTab) {
            totalRows = cartLines().size();
            visible = CART_VISIBLE;
        } else if (showOrdersTab) {
            totalRows = data.orders().size();
            visible = ORDERS_VISIBLE;
        } else {
            totalRows = (filteredOffers.size() + COLS - 1) / COLS;
            visible = ROWS;
        }
        int maxScroll = Math.max(0, totalRows - visible);
        if (scrollY < 0 && scrollRow < maxScroll) {
            scrollRow++;
            return true;
        } else if (scrollY > 0 && scrollRow > 0) {
            scrollRow--;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
