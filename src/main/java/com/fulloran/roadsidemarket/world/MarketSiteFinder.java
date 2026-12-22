package com.fulloran.roadsidemarket.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Finds a plot for the first shop. Any plot is graded and cleared by NewShopBuilder,
 * so the flattest natural spot in range is chosen instead of demanding a perfectly
 * clean one (normal terrain almost never has one because of trees, plants and hills).
 */
public final class MarketSiteFinder {
    private static final int SEARCH_MIN_SQ = 24 * 24;
    private static final int SEARCH_MAX_SQ = 96 * 96;
    private static final int MAX_COARSE_SPREAD = 12;
    private static final int MAX_SPREAD = 10;

    private MarketSiteFinder() {}

    public record Site(int x, int y, int z) {}

    public static Site find(ServerLevel level, BlockPos near) {
        var offsets = new ArrayList<BlockPos>();
        for (int dx = -96; dx <= 96; dx += 8) {
            for (int dz = -96; dz <= 96; dz += 8) {
                int distance = dx * dx + dz * dz;
                if (distance >= SEARCH_MIN_SQ && distance <= SEARCH_MAX_SQ) {
                    offsets.add(new BlockPos(dx, 0, dz));
                }
            }
        }
        offsets.sort(Comparator.comparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ()));

        Site best = null;
        int bestQuality = Integer.MAX_VALUE;
        Site lastResort = null;
        int lastResortSpread = Integer.MAX_VALUE;

        for (BlockPos offset : offsets) {
            int x = near.getX() + offset.getX() - NewShopBuilder.WIDTH / 2;
            int z = near.getZ() + offset.getZ() - NewShopBuilder.DEPTH / 2;

            int coarseMin = Integer.MAX_VALUE;
            int coarseMax = Integer.MIN_VALUE;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int dx : new int[]{0, NewShopBuilder.WIDTH / 2, NewShopBuilder.WIDTH - 1}) {
                for (int dz : new int[]{0, NewShopBuilder.DEPTH / 2, NewShopBuilder.DEPTH - 1}) {
                    int h = groundHeight(level, x + dx, z + dz, pos);
                    coarseMin = Math.min(coarseMin, h);
                    coarseMax = Math.max(coarseMax, h);
                }
            }
            int coarseSpread = coarseMax - coarseMin;
            if (coarseSpread > MAX_COARSE_SPREAD || coarseMax > level.getMaxY() - 14) {
                if (coarseSpread < lastResortSpread && coarseMax <= level.getMaxY() - 14) {
                    lastResortSpread = coarseSpread;
                    lastResort = new Site(x, coarseMax - 1, z);
                }
                continue;
            }

            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            int dirty = 0;
            for (int dx = 0; dx < NewShopBuilder.WIDTH; dx++) {
                for (int dz = 0; dz < NewShopBuilder.DEPTH; dz++) {
                    int h = groundHeight(level, x + dx, z + dz, pos);
                    min = Math.min(min, h);
                    max = Math.max(max, h);
                    BlockState top = level.getBlockState(pos.set(x + dx, h - 1, z + dz));
                    BlockState above = level.getBlockState(pos.set(x + dx, h, z + dz));
                    if (!natural(top) || !above.getFluidState().isEmpty()
                            || !(above.isAir() || above.canBeReplaced())) {
                        dirty++;
                    }
                }
            }
            int spread = max - min;
            if (spread > MAX_SPREAD) {
                if (spread < lastResortSpread) {
                    lastResortSpread = spread;
                    lastResort = new Site(x, max - 1, z);
                }
                continue;
            }
            // Prefer flat land: height spread dominates, non-natural surface (water, logs, roofs) counts against it
            int quality = spread * 8 + dirty * 2;
            if (quality < bestQuality) {
                bestQuality = quality;
                best = new Site(x, max - 1, z);
            }
        }
        if (best != null) {
            return best;
        }
        if (lastResort != null) {
            return lastResort;
        }
        int x = near.getX() - NewShopBuilder.WIDTH / 2;
        int z = near.getZ() - NewShopBuilder.DEPTH / 2;
        return new Site(x, groundHeight(level, near.getX(), near.getZ(), new BlockPos.MutableBlockPos()) - 1, z);
    }

    /** Ground-level height (first free block above real terrain), skipping trunks, leaves and water. */
    private static int groundHeight(ServerLevel level, int x, int z, BlockPos.MutableBlockPos pos) {
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int y = surface - 1, steps = 0; y >= level.getMinY() && steps < 48; y--, steps++) {
            if (natural(level.getBlockState(pos.set(x, y, z)))) {
                return y + 1;
            }
        }
        return surface;
    }

    private static boolean natural(BlockState state) {
        return state.is(BlockTags.DIRT)
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.GRANITE) || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.TUFF) || state.is(Blocks.CALCITE)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.ICE)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MUD);
    }
}
