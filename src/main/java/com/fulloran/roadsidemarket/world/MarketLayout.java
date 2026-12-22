package com.fulloran.roadsidemarket.world;

import com.fulloran.roadsidemarket.economy.MarketWorldState;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import com.fulloran.roadsidemarket.entity.MarketGuardGolemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * The market complex is a single modern (deepslate / cyan / yellow) shop on the start spot;
 * older two-building layouts are collapsed into it once.
 */
public final class MarketLayout {
    private static final int CLASSIC_WIDTH = 31;
    private static final int CLASSIC_DEPTH = 21;
    private static final int MODERN_INSET_X = 5; // centres the 21-wide shop inside the old 31-wide classic plot
    private static final int MODERN_INSET_Z = 3; // puts the modern front wall on the classic front line

    private MarketLayout() {
    }

    /** startSpawn is null when nothing was built; migrated is true when old buildings were removed in this call. */
    public record Built(BlockPos startSpawn, boolean migrated) {
    }

    public static Built ensure(ServerLevel level, MarketWorldState state, BlockPos near) {
        if (!state.hasStartMarketSpawned()
                && state.getZoneOfSize(MarketWorldState.CLASSIC_SPAN_X, MarketWorldState.CLASSIC_SPAN_Z).isEmpty()
                && state.getZoneOfSize(MarketWorldState.MODERN_SPAN_X, MarketWorldState.MODERN_SPAN_Z).isEmpty()) {
            return new Built(buildModernStart(level, state, near), false);
        }
        if (state.hasSingleShopLayout()) {
            if (state.hasStartMarketSpawned()) {
                upgradeExistingShop(level, state,
                        state.getZoneOfSize(MarketWorldState.MODERN_SPAN_X, MarketWorldState.MODERN_SPAN_Z).orElse(null));
                return new Built(null, false);
            }
            return new Built(buildModernStart(level, state, near), false);
        }
        return collapseToSingleShop(level, state, near);
    }

    /** Brings a shop built by an older version up to date and refreshes its modded-goods display wall. */
    private static void upgradeExistingShop(ServerLevel level, MarketWorldState state,
                                            MarketWorldState.SecurityZone modern) {
        if (modern == null) {
            return;
        }
        if (!state.hasSurroundingsCleared()) {
            NewShopBuilder.gradeSurroundings(level, modern.minX(), modern.minY(), modern.minZ());
            state.markSurroundingsCleared();
        }
        if (!state.hasShopRefreshed()) {
            NewShopBuilder.applyDecor(level, modern.minX(), modern.minY(), modern.minZ());
            state.markShopRefreshed();
        }
        NewShopBuilder.refreshModShelves(level, modern.minX(), modern.minY(), modern.minZ());
    }

    private static Built collapseToSingleShop(ServerLevel level, MarketWorldState state, BlockPos near) {
        MarketWorldState.SecurityZone classic = state.getZoneOfSize(
                MarketWorldState.CLASSIC_SPAN_X, MarketWorldState.CLASSIC_SPAN_Z).orElse(null);
        MarketWorldState.SecurityZone modern = state.getZoneOfSize(
                MarketWorldState.MODERN_SPAN_X, MarketWorldState.MODERN_SPAN_Z).orElse(null);

        if (state.hasDesignsSwapped() && modern != null) {
            // Modern shop already stands on the start spot: keep it, remove the classic second shop
            discardStaff(level, classic);
            if (classic != null) {
                wipe(level, classic.minX(), classic.minY(), classic.minZ(), CLASSIC_WIDTH, CLASSIC_DEPTH);
                wipeWalkway(level, classic, modern);
                state.removeSecurityZone(classic);
            }
            state.markSingleShopLayout();
            upgradeExistingShop(level, state, modern);
            return new Built(modernSpawn(modern), classic != null);
        }

        int cx, cy, cz;
        if (classic != null) {
            cx = classic.minX();
            cy = classic.minY();
            cz = classic.minZ();
        } else if (modern != null) {
            cx = modern.minX() - MODERN_INSET_X;
            cy = modern.minY();
            cz = modern.minZ() - MODERN_INSET_Z;
        } else {
            cx = near.getX() + 20;
            cz = near.getZ() + 20;
            cy = level.getHeight(Heightmap.Types.WORLD_SURFACE,
                    cx + CLASSIC_WIDTH / 2, cz + CLASSIC_DEPTH / 2) - 1;
        }
        int mox = cx + MODERN_INSET_X;
        int moz = cz + MODERN_INSET_Z;
        boolean existed = classic != null || modern != null;

        discardStaff(level, classic, modern);
        if (classic != null) {
            wipeKeeping(level, cx, cy, cz, CLASSIC_WIDTH, CLASSIC_DEPTH,
                    mox, moz, NewShopBuilder.WIDTH, NewShopBuilder.DEPTH);
            if (modern != null) {
                wipeWalkway(level, classic, modern);
            }
            state.removeSecurityZone(classic);
        }
        if (modern != null) {
            wipe(level, modern.minX(), cy, modern.minZ(), NewShopBuilder.WIDTH, NewShopBuilder.DEPTH);
            state.removeSecurityZone(modern);
        }

        NewShopBuilder.buildAt(level, mox, cy, moz);
        state.addSecurityZone(new MarketWorldState.SecurityZone(
                mox, cy, moz, mox + NewShopBuilder.WIDTH - 1, cy + 10, moz + NewShopBuilder.DEPTH - 1));
        state.markStartMarketSpawned();
        state.markSingleShopLayout();
        state.markShopRefreshed();
        state.markSurroundingsCleared();
        return new Built(new BlockPos(mox + 10, cy + 1, moz + 7), existed);
    }

    private static BlockPos buildModernStart(ServerLevel level, MarketWorldState state, BlockPos near) {
        MarketSiteFinder.Site site = MarketSiteFinder.find(level, near);
        if (site == null) {
            com.fulloran.roadsidemarket.RoadsideMarketMod.LOGGER.warn("No suitable market site near {}", near);
            return null;
        }
        int ox = site.x(), baseY = site.y(), oz = site.z();
        NewShopBuilder.buildAt(level, ox, baseY, oz);
        state.addSecurityZone(new MarketWorldState.SecurityZone(
                ox, baseY, oz, ox + NewShopBuilder.WIDTH - 1, baseY + 10, oz + NewShopBuilder.DEPTH - 1));
        state.markStartMarketSpawned();
        state.markSingleShopLayout();
        state.markShopRefreshed();
        state.markSurroundingsCleared();
        return new BlockPos(ox + 10, baseY + 1, oz + 7);
    }
    private static BlockPos modernSpawn(MarketWorldState.SecurityZone zone) {
        return new BlockPos(zone.minX() + 10, zone.minY() + 1, zone.minZ() + 7);
    }

    /** Clears a demolished building and restores the ground to grass. */
    private static void wipe(ServerLevel level, int x0, int baseY, int z0, int w, int d) {
        wipeKeeping(level, x0, baseY, z0, w, d, x0, z0, 0, 0);
    }

    /** Clears a demolished building; the ground stays untouched under the keep rectangle (the new building overlays it). */
    private static void wipeKeeping(ServerLevel level, int x0, int baseY, int z0, int w, int d,
                                    int keepX0, int keepZ0, int keepW, int keepD) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int wx = x0 + x;
                int wz = z0 + z;
                for (int dy = 1; dy <= 12; dy++) {
                    level.setBlock(pos.set(wx, baseY + dy, wz), Blocks.AIR.defaultBlockState(), 3);
                }
                boolean kept = wx >= keepX0 && wx < keepX0 + keepW && wz >= keepZ0 && wz < keepZ0 + keepD;
                if (!kept) {
                    level.setBlock(pos.set(wx, baseY, wz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                }
            }
        }
    }

    /** Removes the andesite path that used to connect the two buildings. */
    private static void wipeWalkway(ServerLevel level, MarketWorldState.SecurityZone classicZone,
                                    MarketWorldState.SecurityZone modernZone) {
        MarketWorldState.SecurityZone north = classicZone.minZ() < modernZone.minZ() ? classicZone : modernZone;
        MarketWorldState.SecurityZone south = north == classicZone ? modernZone : classicZone;
        int x0 = classicZone.minX() + CLASSIC_WIDTH / 2 - 1;
        int baseY = classicZone.minY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = north.maxZ() + 1; z < south.minZ(); z++) {
            for (int x = x0; x <= x0 + 2; x++) {
                level.setBlock(pos.set(x, baseY, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                level.setBlock(pos.set(x, baseY + 1, z), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.set(x, baseY + 2, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private static void discardStaff(ServerLevel level, MarketWorldState.SecurityZone... zones) {
        for (MarketWorldState.SecurityZone zone : zones) {
            if (zone == null) {
                continue;
            }
            AABB area = zoneBox(zone);
            for (DepartmentVendorEntity vendor : level.getEntitiesOfClass(DepartmentVendorEntity.class, area.inflate(4.0))) {
                vendor.discard();
            }
            // Guards roam freely, so match them by their recorded home post
            for (MarketGuardGolemEntity guard : level.getEntitiesOfClass(MarketGuardGolemEntity.class, area.inflate(32.0))) {
                if (zone.contains(guard.getHomePos()) || area.inflate(2.0).contains(guard.position())) {
                    guard.discard();
                }
            }
        }
    }

    private static AABB zoneBox(MarketWorldState.SecurityZone zone) {
        return new AABB(zone.minX(), zone.minY(), zone.minZ(), zone.maxX() + 1, zone.maxY() + 2, zone.maxZ() + 1);
    }
}
