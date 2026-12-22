package com.fulloran.roadsidemarket;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class RoadsideMarketConfig {
    public static volatile boolean teleportToMarketOnFirstJoin = true;
    public static volatile boolean overrideWorldSpawn = true;

    public static volatile double buyPriceMultiplier = 1.0;
    public static volatile double sellPriceMultiplier = 1.0;
    public static volatile double dailyDealDiscount = 0.70;
    public static volatile double vipDiscount = 0.95;
    public static volatile double dailySurplusBonus = 1.50;

    public static volatile int deliveryDelayDays = 2;
    public static volatile int vipDeliveryDelayDays = 1;
    public static volatile double rareCooldownMultiplier = 1.0;

    public static volatile boolean includeModdedItems = true;
    public static volatile List<String> excludedModNamespaces = List.of();

    public static volatile boolean showSupportButton = true;
    public static volatile String supportUrl = "";

    private static boolean loaded = false;

    private RoadsideMarketConfig() {
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = FabricLoader.getInstance().getConfigDir().resolve("roadside_market.json");
        JsonObject root = new JsonObject();
        if (Files.exists(file)) {
            try {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed != null && parsed.isJsonObject()) {
                    root = parsed.getAsJsonObject();
                }
            } catch (Exception e) {
                RoadsideMarketMod.LOGGER.warn("Could not read config {}, using defaults: {}", file, e.getMessage());
                root = new JsonObject();
            }
        }

        teleportToMarketOnFirstJoin = readBool(root, "teleportToMarketOnFirstJoin", teleportToMarketOnFirstJoin);
        overrideWorldSpawn = readBool(root, "overrideWorldSpawn", overrideWorldSpawn);

        buyPriceMultiplier = clamp(readDouble(root, "buyPriceMultiplier", buyPriceMultiplier), 0.05, 100.0);
        sellPriceMultiplier = clamp(readDouble(root, "sellPriceMultiplier", sellPriceMultiplier), 0.05, 100.0);
        dailyDealDiscount = clamp(readDouble(root, "dailyDealDiscount", dailyDealDiscount), 0.05, 1.0);
        vipDiscount = clamp(readDouble(root, "vipDiscount", vipDiscount), 0.05, 1.0);
        dailySurplusBonus = clamp(readDouble(root, "dailySurplusBonus", dailySurplusBonus), 1.0, 10.0);

        deliveryDelayDays = clamp(readInt(root, "deliveryDelayDays", deliveryDelayDays), 0, 30);
        vipDeliveryDelayDays = clamp(readInt(root, "vipDeliveryDelayDays", vipDeliveryDelayDays), 0, 30);
        rareCooldownMultiplier = clamp(readDouble(root, "rareCooldownMultiplier", rareCooldownMultiplier), 0.0, 10.0);

        includeModdedItems = readBool(root, "includeModdedItems", includeModdedItems);
        excludedModNamespaces = readStringList(root, "excludedModNamespaces", List.of());

        showSupportButton = readBool(root, "showSupportButton", showSupportButton);
        String url = root.has("supportUrl") && root.get("supportUrl").isJsonPrimitive()
                ? root.get("supportUrl").getAsString().trim() : supportUrl;
        supportUrl = url.startsWith("https://") || url.startsWith("http://") ? url : "";

        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, toJson(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RoadsideMarketMod.LOGGER.warn("Could not write config {}: {}", file, e.getMessage());
        }
    }

    public static boolean hasSupportUrl() {
        return showSupportButton && !supportUrl.isEmpty();
    }

    private static String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("teleportToMarketOnFirstJoin", teleportToMarketOnFirstJoin);
        o.addProperty("overrideWorldSpawn", overrideWorldSpawn);
        o.addProperty("buyPriceMultiplier", buyPriceMultiplier);
        o.addProperty("sellPriceMultiplier", sellPriceMultiplier);
        o.addProperty("dailyDealDiscount", dailyDealDiscount);
        o.addProperty("vipDiscount", vipDiscount);
        o.addProperty("dailySurplusBonus", dailySurplusBonus);
        o.addProperty("deliveryDelayDays", deliveryDelayDays);
        o.addProperty("vipDeliveryDelayDays", vipDeliveryDelayDays);
        o.addProperty("rareCooldownMultiplier", rareCooldownMultiplier);
        o.addProperty("includeModdedItems", includeModdedItems);
        JsonArray arr = new JsonArray();
        for (String ns : excludedModNamespaces) {
            arr.add(ns);
        }
        o.add("excludedModNamespaces", arr);
        o.addProperty("showSupportButton", showSupportButton);
        o.addProperty("supportUrl", supportUrl);
        return new GsonBuilder().setPrettyPrinting().create().toJson(o) + "\n";
    }

    private static boolean readBool(JsonObject o, String key, boolean def) {
        try {
            if (o.has(key) && o.get(key).isJsonPrimitive()) {
                return o.get(key).getAsBoolean();
            }
        } catch (Exception ignored) {
        }
        return def;
    }

    private static double readDouble(JsonObject o, String key, double def) {
        try {
            if (o.has(key) && o.get(key).isJsonPrimitive()) {
                double v = o.get(key).getAsDouble();
                if (Double.isFinite(v)) {
                    return v;
                }
            }
        } catch (Exception ignored) {
        }
        return def;
    }

    private static int readInt(JsonObject o, String key, int def) {
        return (int) Math.round(readDouble(o, key, def));
    }

    private static List<String> readStringList(JsonObject o, String key, List<String> def) {
        try {
            if (o.has(key) && o.get(key).isJsonArray()) {
                List<String> out = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray(key)) {
                    if (e.isJsonPrimitive()) {
                        String s = e.getAsString().trim();
                        if (!s.isEmpty()) {
                            out.add(s);
                        }
                    }
                }
                return List.copyOf(out);
            }
        } catch (Exception ignored) {
        }
        return def;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
