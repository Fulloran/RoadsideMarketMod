package com.fulloran.roadsidemarket.world;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Finds the single Roadside Market spawned by the concentric-rings placement. */
public final class MarketLocator {
    public static final TagKey<Structure> MARKET_STRUCTURE_TAG =
            TagKey.create(Registries.STRUCTURE, RoadsideMarketMod.id("market"));

    // Only successful lookups are cached: a structure may not be generated/registered yet.
    private static final Map<ResourceKey<Level>, BlockPos> CACHE = new ConcurrentHashMap<>();

    private MarketLocator() {
    }

    public static BlockPos find(ServerLevel level, BlockPos from) {
        BlockPos cached = CACHE.get(level.dimension());
        if (cached != null) return cached;
        BlockPos found = level.findNearestMapStructure(MARKET_STRUCTURE_TAG, from, 200, false);
        if (found != null) {
            BlockPos immutable = found.immutable();
            CACHE.put(level.dimension(), immutable);
            return immutable;
        }
        return null;
    }

    public static void clearCache() {
        CACHE.clear();
    }
}
