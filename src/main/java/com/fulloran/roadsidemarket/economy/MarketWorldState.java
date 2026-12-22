package com.fulloran.roadsidemarket.economy;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.*;

public class MarketWorldState extends SavedData {

    public record SecurityZone(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public static final Codec<SecurityZone> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.INT.fieldOf("min_x").forGetter(SecurityZone::minX),
                Codec.INT.fieldOf("min_y").forGetter(SecurityZone::minY),
                Codec.INT.fieldOf("min_z").forGetter(SecurityZone::minZ),
                Codec.INT.fieldOf("max_x").forGetter(SecurityZone::maxX),
                Codec.INT.fieldOf("max_y").forGetter(SecurityZone::maxY),
                Codec.INT.fieldOf("max_z").forGetter(SecurityZone::maxZ)
        ).apply(inst, SecurityZone::new));

        public boolean contains(BlockPos pos) {
            return pos.getX() >= minX && pos.getX() <= maxX
                    && pos.getY() >= minY && pos.getY() <= maxY
                    && pos.getZ() >= minZ && pos.getZ() <= maxZ;
        }

        public static SecurityZone fromBoundingBox(BoundingBox box) {
            return new SecurityZone(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }
    }

    public record DeliveryOrder(
            String orderId,
            String playerUuid,
            String offerId,
            int quantity,
            long readyDay,
            boolean delivered,
            boolean pieces
    ) {
        public static final Codec<DeliveryOrder> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("order_id").forGetter(DeliveryOrder::orderId),
                Codec.STRING.fieldOf("player_uuid").forGetter(DeliveryOrder::playerUuid),
                Codec.STRING.fieldOf("offer_id").forGetter(DeliveryOrder::offerId),
                Codec.INT.fieldOf("quantity").forGetter(DeliveryOrder::quantity),
                Codec.LONG.fieldOf("ready_day").forGetter(DeliveryOrder::readyDay),
                Codec.BOOL.fieldOf("delivered").forGetter(DeliveryOrder::delivered),
                Codec.BOOL.optionalFieldOf("pieces", false).forGetter(DeliveryOrder::pieces)
        ).apply(inst, DeliveryOrder::new));

        public DeliveryOrder markDelivered() {
            return new DeliveryOrder(orderId, playerUuid, offerId, quantity, readyDay, true, pieces);
        }
    }

    public record MailboxLocation(String playerUuid, int x, int y, int z) {
        public static final Codec<MailboxLocation> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("player_uuid").forGetter(MailboxLocation::playerUuid),
                Codec.INT.fieldOf("x").forGetter(MailboxLocation::x),
                Codec.INT.fieldOf("y").forGetter(MailboxLocation::y),
                Codec.INT.fieldOf("z").forGetter(MailboxLocation::z)
        ).apply(inst, MailboxLocation::new));

        public BlockPos toBlockPos() {
            return new BlockPos(x, y, z);
        }
    }

    public record PlacedBlockPos(int x, int y, int z) {
        public static final Codec<PlacedBlockPos> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.INT.fieldOf("x").forGetter(PlacedBlockPos::x),
                Codec.INT.fieldOf("y").forGetter(PlacedBlockPos::y),
                Codec.INT.fieldOf("z").forGetter(PlacedBlockPos::z)
        ).apply(inst, PlacedBlockPos::new));
    }

    public record CooldownEntry(String key, long lastDay) {
        public static final Codec<CooldownEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("key").forGetter(CooldownEntry::key),
                Codec.LONG.fieldOf("last_day").forGetter(CooldownEntry::lastDay)
        ).apply(inst, CooldownEntry::new));
    }

    public static final Codec<MarketWorldState> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            SecurityZone.CODEC.listOf().optionalFieldOf("security_zones", List.of()).forGetter(s -> s.securityZones),
            Codec.LONG.optionalFieldOf("deal_day", -1L).forGetter(s -> s.dealDay),
            Codec.STRING.optionalFieldOf("deal_buy_id", "").forGetter(s -> s.dailyDealBuyId),
            Codec.STRING.optionalFieldOf("deal_sell_id", "").forGetter(s -> s.dailyDealSellId),
            DeliveryOrder.CODEC.listOf().optionalFieldOf("orders", List.of()).forGetter(s -> s.orders),
            MailboxLocation.CODEC.listOf().optionalFieldOf("mailboxes", List.of()).forGetter(s -> s.mailboxes),
            CooldownEntry.CODEC.listOf().optionalFieldOf("cooldowns", List.of()).forGetter(s -> s.exportCooldowns()),
            Codec.BOOL.optionalFieldOf("start_market_spawned", false).forGetter(s -> s.startMarketSpawned),
            Codec.BOOL.optionalFieldOf("new_shop_built", false).forGetter(s -> s.newShopBuilt),
            Codec.BOOL.optionalFieldOf("designs_swapped", false).forGetter(s -> s.designsSwapped),
            Codec.BOOL.optionalFieldOf("single_shop", false).forGetter(s -> s.singleShopLayout),
            Codec.BOOL.optionalFieldOf("shop_refreshed", false).forGetter(s -> s.shopRefreshed),
            Codec.BOOL.optionalFieldOf("surroundings_cleared", false).forGetter(s -> s.surroundingsCleared),
            PlacedBlockPos.CODEC.listOf().optionalFieldOf("player_placed_blocks", List.of())
                    .forGetter(s -> s.playerPlacedBlocks.stream()
                            .map(p -> new PlacedBlockPos(p.getX(), p.getY(), p.getZ()))
                            .toList())
    ).apply(inst, MarketWorldState::new));

    public static final SavedDataType<MarketWorldState> TYPE = new SavedDataType<>(
            RoadsideMarketMod.id("market_world_state"),
            MarketWorldState::new,
            CODEC,
            DataFixTypes.LEVEL
    );

    private final List<SecurityZone> securityZones = new ArrayList<>();
    private long dealDay = -1L;
    private String dailyDealBuyId = "";
    private String dailyDealSellId = "";
    private final List<DeliveryOrder> orders = new ArrayList<>();
    private final List<MailboxLocation> mailboxes = new ArrayList<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private boolean startMarketSpawned = false;
    private boolean newShopBuilt = false;
    private boolean designsSwapped = false;
    private boolean singleShopLayout = false;
    private boolean shopRefreshed = false;
    private boolean surroundingsCleared = false;
    private final Set<BlockPos> playerPlacedBlocks = new HashSet<>();

    public static final int CLASSIC_SPAN_X = 30;
    public static final int CLASSIC_SPAN_Z = 20;
    public static final int MODERN_SPAN_X = 20;
    public static final int MODERN_SPAN_Z = 14;

    public MarketWorldState() {
    }

    public MarketWorldState(List<SecurityZone> zones, long dealDay, String buyId, String sellId,
                            List<DeliveryOrder> orders, List<MailboxLocation> mailboxes,
                            List<CooldownEntry> cooldownEntries, boolean startMarketSpawned, boolean newShopBuilt,
                            boolean designsSwapped, boolean singleShopLayout, boolean shopRefreshed,
                            boolean surroundingsCleared, List<PlacedBlockPos> playerPlacedBlocks) {
        this.securityZones.addAll(zones);
        this.dealDay = dealDay;
        this.dailyDealBuyId = buyId;
        this.dailyDealSellId = sellId;
        this.orders.addAll(orders);
        this.mailboxes.addAll(mailboxes);
        for (CooldownEntry e : cooldownEntries) {
            this.cooldowns.put(e.key(), e.lastDay());
        }
        this.startMarketSpawned = startMarketSpawned;
        this.newShopBuilt = newShopBuilt;
        this.designsSwapped = designsSwapped;
        this.singleShopLayout = singleShopLayout;
        this.shopRefreshed = shopRefreshed;
        this.surroundingsCleared = surroundingsCleared;
        for (PlacedBlockPos p : playerPlacedBlocks) {
            this.playerPlacedBlocks.add(new BlockPos(p.x(), p.y(), p.z()));
        }
    }

    public boolean isPlayerPlacedBlock(BlockPos pos) {
        return playerPlacedBlocks.contains(pos);
    }

    public void markPlayerPlacedBlock(BlockPos pos) {
        if (playerPlacedBlocks.add(pos.immutable())) {
            setDirty();
        }
    }

    public void unmarkPlayerPlacedBlock(BlockPos pos) {
        if (playerPlacedBlocks.remove(pos)) {
            setDirty();
        }
    }

    public boolean hasStartMarketSpawned() {
        return startMarketSpawned;
    }

    public void markStartMarketSpawned() {
        this.startMarketSpawned = true;
        setDirty();
    }

    /** Zone of the start market: the modern shop (21x15) in current and swapped layouts, the classic market (31x21) in old ones. */
    public Optional<SecurityZone> getStartMarketZone() {
        return singleShopLayout || designsSwapped
                ? getZoneOfSize(MODERN_SPAN_X, MODERN_SPAN_Z)
                : getZoneOfSize(CLASSIC_SPAN_X, CLASSIC_SPAN_Z);
    }

    /** Floor spawn inside the start market. */
    public Optional<BlockPos> getStartMarketSpawn() {
        return getStartMarketZone().map(zone -> new BlockPos(zone.minX() + 10, zone.minY() + 1,
                singleShopLayout || designsSwapped ? zone.minZ() + 7 : zone.minZ() + 14));
    }

    public Optional<SecurityZone> getZoneOfSize(int spanX, int spanZ) {
        for (SecurityZone zone : securityZones) {
            if (zone.maxX() - zone.minX() == spanX && zone.maxZ() - zone.minZ() == spanZ) {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }

    public boolean hasDesignsSwapped() {
        return designsSwapped;
    }

    public boolean hasSingleShopLayout() {
        return singleShopLayout;
    }

    public void markSingleShopLayout() {
        this.singleShopLayout = true;
        setDirty();
    }

    public boolean hasShopRefreshed() {
        return shopRefreshed;
    }

    public void markShopRefreshed() {
        this.shopRefreshed = true;
        setDirty();
    }

    public boolean hasSurroundingsCleared() {
        return surroundingsCleared;
    }

    public void markSurroundingsCleared() {
        this.surroundingsCleared = true;
        setDirty();
    }

    private List<CooldownEntry> exportCooldowns() {
        List<CooldownEntry> list = new ArrayList<>(cooldowns.size());
        cooldowns.forEach((k, v) -> list.add(new CooldownEntry(k, v)));
        return list;
    }

    public static MarketWorldState get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public static long currentGameDay(ServerLevel level) {
        return level.getOverworldClockTime() / 24000L;
    }

    public void addSecurityZone(SecurityZone zone) {
        if (!securityZones.contains(zone)) {
            securityZones.add(zone);
            setDirty();
        }
    }

    public void removeSecurityZone(SecurityZone zone) {
        if (securityZones.remove(zone)) {
            setDirty();
        }
    }

    public boolean isInSecurityZone(BlockPos pos) {
        for (SecurityZone zone : securityZones) {
            if (zone.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    public Optional<SecurityZone> getZoneAt(BlockPos pos) {
        for (SecurityZone zone : securityZones) {
            if (zone.contains(pos)) {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }

    public void ensureDailyDeals(ServerLevel level) {
        long today = currentGameDay(level);
        if (dealDay != today || dailyDealBuyId.isEmpty() || dailyDealSellId.isEmpty()) {
            dealDay = today;
            List<MarketOffer> buyCandidates = MarketCatalog.getDailyBuyDealCandidates();
            List<MarketOffer> sellCandidates = MarketCatalog.getDailySellDealCandidates();
            Random rng = new Random(level.getSeed() ^ (today * 6364136223846793005L + 1442695040888963407L));
            dailyDealBuyId = buyCandidates.isEmpty() ? "" : buyCandidates.get(rng.nextInt(buyCandidates.size())).id();
            dailyDealSellId = sellCandidates.isEmpty() ? "" : sellCandidates.get(rng.nextInt(sellCandidates.size())).id();
            setDirty();
        }
    }

    public String getDailyDealBuyId() {
        return dailyDealBuyId;
    }

    public String getDailyDealSellId() {
        return dailyDealSellId;
    }

    private static String cooldownKey(UUID playerUuid, String offerId) {
        return playerUuid.toString() + "::" + offerId;
    }

    public long getRemainingCooldownDays(UUID playerUuid, MarketOffer offer, long today) {
        int cd = offer.effectiveCooldownDays();
        if (cd <= 0) {
            return 0;
        }
        Long last = cooldowns.get(cooldownKey(playerUuid, offer.id()));
        if (last == null) {
            return 0;
        }
        long elapsed = today - last;
        return Math.max(0, cd - elapsed);
    }

    public void recordPurchase(UUID playerUuid, String offerId, long today) {
        cooldowns.put(cooldownKey(playerUuid, offerId), today);
        setDirty();
    }

    public void setPlayerMailbox(UUID playerUuid, BlockPos pos) {
        String uid = playerUuid.toString();
        mailboxes.removeIf(m -> m.playerUuid().equals(uid));
        mailboxes.add(new MailboxLocation(uid, pos.getX(), pos.getY(), pos.getZ()));
        setDirty();
    }

    public void removeMailboxAt(BlockPos pos) {
        if (mailboxes.removeIf(m -> m.x() == pos.getX() && m.y() == pos.getY() && m.z() == pos.getZ())) {
            setDirty();
        }
    }

    public Optional<BlockPos> getPlayerMailbox(UUID playerUuid) {
        String uid = playerUuid.toString();
        for (MailboxLocation m : mailboxes) {
            if (m.playerUuid().equals(uid)) {
                return Optional.of(m.toBlockPos());
            }
        }
        return Optional.empty();
    }

    public DeliveryOrder addOrder(UUID playerUuid, String offerId, int quantity, long readyDay) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        DeliveryOrder order = new DeliveryOrder(id, playerUuid.toString(), offerId, quantity, readyDay, false, true);
        orders.add(order);
        setDirty();
        return order;
    }

    public List<DeliveryOrder> getPendingOrdersForPlayer(UUID playerUuid) {
        String uid = playerUuid.toString();
        List<DeliveryOrder> result = new ArrayList<>();
        for (DeliveryOrder o : orders) {
            if (o.playerUuid().equals(uid) && !o.delivered()) {
                result.add(o);
            }
        }
        return result;
    }

    public List<DeliveryOrder> getAllPendingOrders() {
        List<DeliveryOrder> result = new ArrayList<>();
        for (DeliveryOrder o : orders) {
            if (!o.delivered()) {
                result.add(o);
            }
        }
        return result;
    }

    public void markOrderDelivered(String orderId) {
        for (int i = 0; i < orders.size(); i++) {
            DeliveryOrder o = orders.get(i);
            if (o.orderId().equals(orderId)) {
                orders.set(i, o.markDelivered());
                setDirty();
                return;
            }
        }
    }
}
