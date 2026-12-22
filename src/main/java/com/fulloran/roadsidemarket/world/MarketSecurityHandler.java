package com.fulloran.roadsidemarket.world;

import com.fulloran.roadsidemarket.block.entity.ParcelCrateBlockEntity;
import com.fulloran.roadsidemarket.economy.MarketWorldState;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import com.fulloran.roadsidemarket.entity.MarketGuardGolemEntity;
import com.fulloran.roadsidemarket.entity.MobileSupplierEntity;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import com.fulloran.roadsidemarket.registry.ModEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class MarketSecurityHandler {
    private static final int EMERGE_TICKS = 64;
    private static final double EMERGE_DEPTH = 1.8;
    public static final int MAX_GUARDS = 2;
    private static final int GUARD_WALL_MARGIN = 2;
    public static final String WARDEN_TAG = "roadside_market_warden";
    private static final int DIG_COOLDOWN_TICKS = 1200;
    private static final List<PendingRevenge> PENDING = new ArrayList<>();
    private static final List<PendingPlacement> PENDING_PLACEMENTS = new ArrayList<>();
    private static final Set<Block> MARKET_STRUCTURE_BLOCKS = Set.of(
            Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_ANDESITE, Blocks.SMOOTH_STONE,
            Blocks.DYED_TERRACOTTA.cyan(), Blocks.CONCRETE.cyan(), Blocks.CONCRETE.white(),
            Blocks.CONCRETE.yellow(), Blocks.CONCRETE.black(), Blocks.STAINED_GLASS.lightBlue(),
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SHELF, Blocks.SPRUCE_SLAB, Blocks.STRIPPED_SPRUCE_LOG,
            Blocks.GLASS, Blocks.WOOL.white(), Blocks.WOOL.yellow(), Blocks.CARPET.cyan(),
            Blocks.VERDANT_FROGLIGHT, Blocks.OCHRE_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT,
            Blocks.CORNFLOWER, Blocks.POPPY, Blocks.DANDELION, Blocks.BLUE_ORCHID,
            Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.POTTED_FLOWERING_AZALEA,
            Blocks.PUMPKIN, Blocks.HONEY_BLOCK,
            Blocks.COBBLESTONE, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.GRAVEL, Blocks.SAND,
            Blocks.RED_SAND, Blocks.STONE, Blocks.ANDESITE, Blocks.DIORITE,
            Blocks.GRANITE, Blocks.TUFF, Blocks.DEEPSLATE, Blocks.CALCITE, Blocks.CLAY, Blocks.MUD,
            Blocks.MOSS_BLOCK, Blocks.ICE, Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW,
            Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.BIRCH_PLANKS, Blocks.NETHER_BRICKS,
            Blocks.RED_NETHER_BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.DYED_TERRACOTTA.red(),
            ModBlocks.VENDING_MACHINE, ModBlocks.ORDER_TERMINAL, ModBlocks.DELIVERY_MAILBOX,
            ModBlocks.PARCEL_CRATE, ModBlocks.MARKET_DISPLAY_COUNTER, ModBlocks.MARKET_SIGN);

    private MarketSecurityHandler() {
    }

    private static final class PendingPlacement {
        final ServerLevel level;
        final BlockPos pos;
        final Block expected;
        final int createdAtTick;

        PendingPlacement(ServerLevel level, BlockPos pos, Block expected, int createdAtTick) {
            this.level = level;
            this.pos = pos;
            this.expected = expected;
            this.createdAtTick = createdAtTick;
        }
    }

    private static final class PendingRevenge {
        final ServerLevel level;
        final UUID wardenId;
        final UUID offenderId;
        final BlockPos home;
        final double lockX, lockY, lockZ;
        final double spawnX, spawnY, spawnZ;
        final float faceYaw;
        int phase = 0; // 0 = emergence (player frozen), 1 = hunting
        int elapsed = 0;

        PendingRevenge(ServerLevel level, UUID wardenId, UUID offenderId, BlockPos home,
                       double lockX, double lockY, double lockZ,
                       double spawnX, double spawnY, double spawnZ, float faceYaw) {
            this.level = level;
            this.wardenId = wardenId;
            this.offenderId = offenderId;
            this.home = home;
            this.lockX = lockX;
            this.lockY = lockY;
            this.lockZ = lockZ;
            this.spawnX = spawnX;
            this.spawnY = spawnY;
            this.spawnZ = spawnZ;
            this.faceYaw = faceYaw;
        }
    }

    public static void register() {
        // Prevent breaking blocks inside Roadside Mini-Mall security zones
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel sl && !player.isCreative()) {
                MarketWorldState data = MarketWorldState.get(sl);
                if (data.isInSecurityZone(pos)) {
                    if (data.isPlayerPlacedBlock(pos)) {
                        data.unmarkPlayerPlacedBlock(pos);
                        return true;
                    }
                    if (isRemovableForeignBlock(sl, pos, state)) {
                        return true;
                    }
                    player.sendOverlayMessage(Component.translatable("message.roadside_market.security_zone_block"));
                    sl.playSound(null, pos, SoundEvents.IRON_GOLEM_HURT, SoundSource.BLOCKS, 0.7f, 0.8f);
                    alertOrSpawnSecurity(sl, pos, player);
                    return false;
                }
            }
            return true;
        });

        // Shop shelves are display-only; remember blocks players place in the zone so they can remove them
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (level instanceof ServerLevel sl) {
                MarketWorldState data = MarketWorldState.get(sl);
                BlockPos pos = hitResult.getBlockPos();
                BlockState clicked = sl.getBlockState(pos);
                if (clicked.getBlock() instanceof ShelfBlock && data.isInSecurityZone(pos)) {
                    player.sendOverlayMessage(Component.translatable("message.roadside_market.shelf_locked"));
                    return InteractionResult.FAIL;
                }
                ItemStack held = player.getItemInHand(hand);
                if (held.getItem() instanceof BlockItem blockItem) {
                    BlockPos placePos = clicked.canBeReplaced() ? pos : pos.relative(hitResult.getDirection());
                    if (data.isInSecurityZone(placePos) && sl.getBlockState(placePos).canBeReplaced()) {
                        PENDING_PLACEMENTS.add(new PendingPlacement(sl, placePos.immutable(), blockItem.getBlock(),
                                sl.getServer().getTickCount()));
                    }
                }
            }
            return InteractionResult.PASS;
        });

        // Protect market vendors and summon Security Golems if attacked
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level instanceof ServerLevel sl && !player.isCreative()) {
                boolean isVendor = entity instanceof DepartmentVendorEntity || entity instanceof MobileSupplierEntity;
                if (isVendor) {
                    boolean protectedVendor = entity instanceof DepartmentVendorEntity
                            || MarketWorldState.get(sl).isInSecurityZone(entity.blockPosition());
                    if (protectedVendor) {
                        player.sendOverlayMessage(Component.translatable("message.roadside_market.security_zone_attack"));
                        sl.playSound(null, entity.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 0.9f, 0.9f);
                        alertOrSpawnSecurity(sl, entity.blockPosition(), player);
                        return InteractionResult.FAIL;
                    }
                }
            }
            return InteractionResult.PASS;
        });

        // Killing a Market Security Golem summons the Warden; afterwards the golem returns
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof MarketGuardGolemEntity guard) || !(guard.level() instanceof ServerLevel sl)) {
                return;
            }
            Player killer = resolveKiller(source);
            if (!(killer instanceof ServerPlayer offender) || killer.isCreative() || killer.isSpectator()) {
                respawnGuard(sl, guard.getHomePos());
                return;
            }
            beginRevenge(sl, guard, offender);
        });
    }

    private static boolean isRemovableForeignBlock(ServerLevel level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (block == ModBlocks.PARCEL_CRATE) {
            return !(level.getBlockEntity(pos) instanceof ParcelCrateBlockEntity be) || be.getContents().isEmpty();
        }
        return !MARKET_STRUCTURE_BLOCKS.contains(block);
    }

    private static Player resolveKiller(DamageSource source) {
        if (source.getEntity() instanceof Player p) {
            return p;
        }
        if (source.getDirectEntity() instanceof Player p) {
            return p;
        }
        return null;
    }

    private static void beginRevenge(ServerLevel level, MarketGuardGolemEntity guard, ServerPlayer offender) {
        BlockPos home = guard.getHomePos();
        Warden warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (warden == null) {
            respawnGuard(level, home);
            return;
        }
        double sx = guard.getX();
        double sy = guard.getY();
        double sz = guard.getZ();
        double dx = offender.getX() - sx;
        double dz = offender.getZ() - sz;
        float faceYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        warden.snapTo(sx, sy - EMERGE_DEPTH, sz, faceYaw, 0.0f);
        warden.setYHeadRot(faceYaw);
        // Без DIG_COOLDOWN активность DIG (приоритетнее FIGHT) перехватывает мозг Хранителя и он не атакует
        keepWardenFighting(warden);
        warden.noPhysics = true;
        warden.setNoGravity(true);
        warden.setNoAi(true);
        warden.setPermanentlyInvulnerable(true);
        warden.setPersistenceRequired();
        warden.setCustomName(Component.translatable("entity.roadside_market.market_warden"));
        warden.setCustomNameVisible(true);
        warden.addTag(WARDEN_TAG);
        level.addFreshEntity(warden);
        level.playSound(null, BlockPos.containing(sx, sy, sz), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.6f, 0.9f);

        // Lock the offender in place for the awakening cinematic
        offender.setDeltaMovement(Vec3.ZERO);
        offender.resetFallDistance();
        offender.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 110, 0, false, false, true));
        offender.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 255, false, false, false));
        offender.sendOverlayMessage(Component.translatable("message.roadside_market.warden_appears"));

        PENDING.add(new PendingRevenge(level, warden.getUUID(), offender.getUUID(), home,
                offender.getX(), offender.getY(), offender.getZ(), sx, sy, sz, faceYaw));
    }

    /** Clears revenge wardens left over from a previous session (their revenge state lives only in memory). */
    public static void onPlayerJoin(ServerLevel level) {
        cleanupOrphanWardens(level);
        enforceGuardLimit(level);
    }

    public static void enforceGuardLimit(ServerLevel level) {
        List<MarketGuardGolemEntity> guards = new ArrayList<>(level.getEntities(ModEntities.MARKET_GUARD_GOLEM,
                g -> g.isAlive()));
        if (guards.size() <= MAX_GUARDS) {
            return;
        }
        BlockPos center = marketCenter(level);
        double cx = center.getX() + 0.5;
        double cy = center.getY();
        double cz = center.getZ() + 0.5;
        guards.sort(Comparator.comparingDouble(g -> g.distanceToSqr(cx, cy, cz)));
        for (int i = MAX_GUARDS; i < guards.size(); i++) {
            MarketGuardGolemEntity extra = guards.get(i);
            level.sendParticles(ParticleTypes.CLOUD, extra.getX(), extra.getY() + 0.9, extra.getZ(),
                    12, 0.4, 0.6, 0.4, 0.02);
            extra.discard();
        }
    }

    private static BlockPos marketCenter(ServerLevel level) {
        MarketWorldState state = MarketWorldState.get(level);
        return state.getStartMarketZone()
                .map(zone -> new BlockPos((zone.minX() + zone.maxX()) / 2, zone.minY() + 1,
                        (zone.minZ() + zone.maxZ()) / 2))
                .orElseGet(() -> state.getStartMarketSpawn().orElse(new BlockPos(0, 64, 0)));
    }

    /** Finds a free standable floor spot inside the market, as close to {@code preferred} as possible. */
    public static BlockPos findFreeGuardSpot(ServerLevel level, BlockPos preferred, Entity ignore) {
        MarketWorldState.SecurityZone zone = MarketWorldState.get(level).getStartMarketZone().orElse(null);
        if (zone == null) {
            return isGuardSpotFree(level, preferred, ignore) ? preferred : findSafeSpotNear(level, preferred);
        }
        int y = zone.minY() + 1;
        int minX = zone.minX() + GUARD_WALL_MARGIN;
        int maxX = zone.maxX() - GUARD_WALL_MARGIN;
        int minZ = zone.minZ() + GUARD_WALL_MARGIN;
        int maxZ = zone.maxZ() - GUARD_WALL_MARGIN;
        if (minX > maxX || minZ > maxZ) {
            minX = zone.minX() + 1;
            maxX = zone.maxX() - 1;
            minZ = zone.minZ() + 1;
            maxZ = zone.maxZ() - 1;
        }
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        double px = preferred.getX() + 0.5;
        double pz = preferred.getZ() + 0.5;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double dx = x + 0.5 - px;
                double dz = z + 0.5 - pz;
                double dist = dx * dx + dz * dz;
                if (dist >= bestDist) {
                    continue;
                }
                BlockPos candidate = new BlockPos(x, y, z);
                if (isGuardSpotFree(level, candidate, ignore)) {
                    best = candidate;
                    bestDist = dist;
                }
            }
        }
        return best != null ? best : findSafeSpotNear(level, preferred);
    }

    private static boolean isGuardSpotFree(ServerLevel level, BlockPos pos, Entity ignore) {
        if (!isStandable(level, pos) || !level.getBlockState(pos.above(2)).isAir()) {
            return false;
        }
        AABB area = new AABB(pos).inflate(0.75, 0.0, 0.75);
        List<LivingEntity> occupied = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != ignore && e.isAlive() && !e.isSpectator());
        return occupied.isEmpty();
    }

    private static void cleanupOrphanWardens(ServerLevel level) {
        Set<UUID> active = new HashSet<>();
        for (PendingRevenge r : PENDING) {
            active.add(r.wardenId);
        }
        boolean removedAny = false;
        for (Warden warden : level.getEntities(EntityTypes.WARDEN,
                w -> isMarketWarden(w) && w.isAlive() && !active.contains(w.getUUID()))) {
            vanishWarden(level, warden);
            removedAny = true;
        }
        if (removedAny) {
            respawnGuardAtMarket(level);
        }
    }

    public static boolean isMarketWarden(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (entity.entityTags().contains(WARDEN_TAG)) {
            return true;
        }
        Component name = entity.getCustomName();
        return name != null && name.getContents() instanceof TranslatableContents tc
                && "entity.roadside_market.market_warden".equals(tc.getKey());
    }

    private static void keepWardenFighting(Warden warden) {
        warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, DIG_COOLDOWN_TICKS);
    }

    private static void respawnGuardAtMarket(ServerLevel level) {
        MarketWorldState state = MarketWorldState.get(level);
        BlockPos home = state.getZoneOfSize(MarketWorldState.MODERN_SPAN_X, MarketWorldState.MODERN_SPAN_Z)
                .map(zone -> new BlockPos(zone.minX() + 6, zone.minY() + 1, zone.minZ() + 4))
                .orElseGet(() -> state.getStartMarketSpawn().orElse(null));
        if (home != null) {
            respawnGuard(level, home);
        }
    }

    public static void tick(MinecraftServer server) {
        if (!PENDING_PLACEMENTS.isEmpty()) {
            int now = server.getTickCount();
            Iterator<PendingPlacement> pit = PENDING_PLACEMENTS.iterator();
            while (pit.hasNext()) {
                PendingPlacement pending = pit.next();
                if (pending.createdAtTick >= now) {
                    continue;
                }
                pit.remove();
                if (pending.level.getBlockState(pending.pos).is(pending.expected)) {
                    MarketWorldState.get(pending.level).markPlayerPlacedBlock(pending.pos);
                }
            }
        }
        if (server.getTickCount() % 40 == 0) {
            for (ServerLevel lvl : server.getAllLevels()) {
                cleanupOrphanWardens(lvl);
                enforceGuardLimit(lvl);
            }
        }
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<PendingRevenge> it = PENDING.iterator();
        while (it.hasNext()) {
            PendingRevenge r = it.next();
            ServerLevel level = r.level;
            ServerPlayer offender = server.getPlayerList().getPlayer(r.offenderId);
            Entity entity = level.getEntityInAnyDimension(r.wardenId);
            Warden warden = entity instanceof Warden w ? w : null;
            boolean wardenAlive = warden != null && warden.isAlive();

            boolean offenderGone = offender == null || !offender.isAlive()
                    || offender.isCreative() || offender.isSpectator();

            if (!wardenAlive || offenderGone) {
                it.remove();
                if (wardenAlive) {
                    vanishWarden(level, warden);
                }
                if (offender != null) {
                    unfreeze(offender);
                }
                respawnGuard(level, r.home);
                continue;
            }

            if (r.phase == 0) {
                tickEmerge(level, r, warden, offender);
                r.elapsed++;
                if (r.elapsed >= EMERGE_TICKS) {
                    warden.noPhysics = false;
                    warden.setNoGravity(false);
                    warden.setPos(r.spawnX, r.spawnY, r.spawnZ);
                    warden.setYRot(r.faceYaw);
                    warden.setYHeadRot(r.faceYaw);
                    warden.setNoAi(false);
                    warden.setPermanentlyInvulnerable(false);
                    keepWardenFighting(warden);
                    warden.increaseAngerAt(offender, 150, true);
                    warden.setAttackTarget(offender);
                    warden.setTarget(offender);
                    unfreeze(offender);
                    r.phase = 1;
                    r.elapsed = 0;
                }
            } else {
                tickHunt(level, r, warden, offender);
            }
        }
    }

    private static void tickEmerge(ServerLevel level, PendingRevenge r, Warden warden, ServerPlayer offender) {
        freezePlayer(offender, r);
        if (r.elapsed % 12 == 0) {
            offender.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false, true));
            offender.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 255, false, false, false));
        }

        float progress = Math.min(1f, r.elapsed / (float) EMERGE_TICKS);
        float ease = 1f - (float) Math.pow(1f - progress, 2.4);
        double curY = r.spawnY - EMERGE_DEPTH * (1.0 - ease);
        warden.setDeltaMovement(Vec3.ZERO);
        warden.setPos(r.spawnX, curY, r.spawnZ);
        warden.setYRot(r.faceYaw);
        warden.setYHeadRot(r.faceYaw);

        // Rising sculk pillar
        BlockPos center = BlockPos.containing(r.spawnX, r.spawnY, r.spawnZ);
        level.sendParticles(ParticleTypes.SCULK_SOUL, r.spawnX, r.spawnY + 0.15, r.spawnZ,
                3, 0.45, 0.2 + progress * 0.9, 0.45, 0.02);
        if (r.elapsed % 2 == 0) {
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, r.spawnX, r.spawnY + 0.3, r.spawnZ,
                    2, 0.35, 0.15 + progress * 0.7, 0.35, 0.01);
        }
        if (r.elapsed % 4 == 0) {
            level.sendParticles(ParticleTypes.CLOUD, r.spawnX, r.spawnY + 0.2, r.spawnZ,
                    2, 0.5, 0.1 + progress * 0.5, 0.5, 0.01);
        }

        if (r.elapsed == 24) {
            level.playSound(null, center, SoundEvents.WARDEN_AGITATED, SoundSource.HOSTILE, 1.3f, 0.85f);
        }
        if (r.elapsed == 42) {
            level.playSound(null, center, SoundEvents.WARDEN_ANGRY, SoundSource.HOSTILE, 1.4f, 0.8f);
        }
        if (r.elapsed == EMERGE_TICKS - 12) {
            level.playSound(null, center, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.8f, 0.95f);
        }

        // Converging sculk sparks before the burst
        if (r.elapsed >= EMERGE_TICKS - 12) {
            int chargeTick = r.elapsed - (EMERGE_TICKS - 12);
            double radius = 1.9 - chargeTick * 0.13;
            for (int i = 0; i < 6; i++) {
                double ang = Math.PI * 2 * i / 6 + chargeTick * 0.5;
                double px = r.spawnX + Math.cos(ang) * radius;
                double pz = r.spawnZ + Math.sin(ang) * radius;
                level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, px, r.spawnY + 0.4 + chargeTick * 0.08, pz,
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }

        // Final shockwave
        if (r.elapsed == EMERGE_TICKS - 1) {
            level.playSound(null, center, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0f, 1.0f);
            level.sendParticles(ParticleTypes.SONIC_BOOM, r.spawnX, r.spawnY + 1.6, r.spawnZ,
                    1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, r.spawnX, r.spawnY + 0.3, r.spawnZ,
                    20, 1.6, 0.2, 1.6, 0.05);
            for (int i = 0; i < 32; i++) {
                double angle = Math.PI * 2 * i / 32.0;
                double rad = 2.2 + (i % 3) * 0.5;
                double px = r.spawnX + Math.cos(angle) * rad;
                double pz = r.spawnZ + Math.sin(angle) * rad;
                level.sendParticles(ParticleTypes.SCULK_SOUL, px, r.spawnY + 0.15, pz,
                        1, 0.0, 0.1, 0.0, 0.02);
                if (i % 2 == 0) {
                    level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, px, r.spawnY + 0.3, pz,
                            1, 0.0, 0.1, 0.0, 0.01);
                }
            }
        }
    }

    private static void tickHunt(ServerLevel level, PendingRevenge r, Warden warden, ServerPlayer offender) {
        if (r.elapsed % 10 == 0) {
            keepWardenFighting(warden);
            warden.increaseAngerAt(offender, 60, true);
            warden.setAttackTarget(offender);
            warden.setTarget(offender);
            warden.getNavigation().moveTo(offender, 1.15);
        }
        r.elapsed++;
        if (warden.distanceToSqr(offender) > 80.0 * 80.0) {
            // Never lose the prey: reappear next to a far-away offender
            BlockPos spot = findSafeSpotNear(level, offender.blockPosition());
            level.sendParticles(ParticleTypes.SCULK_SOUL, warden.getX(), warden.getY() + 1.2, warden.getZ(),
                    16, 0.5, 0.9, 0.5, 0.03);
            warden.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, warden.getYRot(), 0.0f);
            level.playSound(null, spot, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.4f, 1.15f);
            level.sendParticles(ParticleTypes.SCULK_SOUL, spot.getX() + 0.5, spot.getY() + 1.2, spot.getZ() + 0.5,
                    16, 0.5, 0.9, 0.5, 0.03);
            warden.increaseAngerAt(offender, 150, true);
            warden.setAttackTarget(offender);
            warden.setTarget(offender);
        }
    }

    private static void freezePlayer(ServerPlayer player, PendingRevenge r) {
        player.setDeltaMovement(Vec3.ZERO);
        if (player.fallDistance != 0.0f) {
            player.resetFallDistance();
        }
        double dx = player.getX() - r.lockX;
        double dy = player.getY() - r.lockY;
        double dz = player.getZ() - r.lockZ;
        if (dx * dx + dy * dy + dz * dz > 1.0E-4) {
            player.teleportTo(r.lockX, r.lockY, r.lockZ);
        }
    }

    private static void unfreeze(ServerPlayer player) {
        player.removeEffect(MobEffects.SLOWNESS);
        player.removeEffect(MobEffects.DARKNESS);
    }

    private static void vanishWarden(ServerLevel level, Warden warden) {
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_HURT, SoundSource.HOSTILE, 1.0f, 0.7f);
        level.sendParticles(ParticleTypes.SCULK_SOUL, warden.getX(), warden.getY() + 1.2, warden.getZ(),
                24, 0.5, 1.0, 0.5, 0.03);
        level.sendParticles(ParticleTypes.CLOUD, warden.getX(), warden.getY() + 0.6, warden.getZ(),
                16, 0.5, 0.8, 0.5, 0.04);
        warden.discard();
    }

    private static void respawnGuard(ServerLevel level, BlockPos home) {
        enforceGuardLimit(level);
        if (level.getEntities(ModEntities.MARKET_GUARD_GOLEM, g -> g.isAlive()).size() >= MAX_GUARDS) {
            return;
        }
        BlockPos spot = findFreeGuardSpot(level, home, null);
        MarketGuardGolemEntity guard = ModEntities.MARKET_GUARD_GOLEM.create(level, EntitySpawnReason.REINFORCEMENT);
        if (guard == null) {
            return;
        }
        guard.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        guard.setHomePos(spot);
        level.addFreshEntity(guard);
        level.playSound(null, spot, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.CLOUD, spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5,
                14, 0.4, 0.6, 0.4, 0.02);
    }

    private static void alertOrSpawnSecurity(ServerLevel level, BlockPos nearPos, Player offender) {
        AABB search = new AABB(nearPos).inflate(28.0);
        List<MarketGuardGolemEntity> guards = level.getEntitiesOfClass(MarketGuardGolemEntity.class, search);
        if (guards.isEmpty()) {
            enforceGuardLimit(level);
            if (level.getEntities(ModEntities.MARKET_GUARD_GOLEM, g -> g.isAlive()).size() < MAX_GUARDS) {
                MarketGuardGolemEntity guard = ModEntities.MARKET_GUARD_GOLEM.create(level, EntitySpawnReason.REINFORCEMENT);
                if (guard != null) {
                    BlockPos spawnPos = findFreeGuardSpot(level, nearPos, null);
                    guard.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
                    guard.setHomePos(spawnPos);
                    guard.setTarget(offender);
                    level.addFreshEntity(guard);
                }
            }
        } else {
            for (MarketGuardGolemEntity guard : guards) {
                guard.setTarget(offender);
            }
        }
    }

    private static BlockPos findSafeSpotNear(ServerLevel level, BlockPos center) {
        for (int r = 0; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 1; dy >= -4; dy--) {
                        BlockPos p = center.offset(dx, dy, dz);
                        if (isStandable(level, p)) {
                            return p;
                        }
                    }
                }
            }
        }
        return center.above();
    }

    private static boolean isStandable(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.below()).isSolidRender();
    }
}
