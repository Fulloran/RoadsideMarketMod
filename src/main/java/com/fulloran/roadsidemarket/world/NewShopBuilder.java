package com.fulloran.roadsidemarket.world;

import com.fulloran.roadsidemarket.economy.MarketCatalog;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import com.fulloran.roadsidemarket.entity.MarketGuardGolemEntity;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import com.fulloran.roadsidemarket.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Modern shop (polished deepslate / cyan / yellow) built at the start market spot. */
public final class NewShopBuilder {
    public static final int WIDTH = 21;
    public static final int DEPTH = 15;
    private static final int FRONT_Z = 3;
    private static final int CLEAR_MARGIN = 5;
    private static final int CLEAR_HEIGHT = 32;

    private NewShopBuilder() {
    }

    /** Builds the modern shop at the given origin, staff included. */
    public static void buildAt(ServerLevel level, int ox, int baseY, int oz) {
        build(level, ox, baseY, oz);
    }

    private static void build(ServerLevel level, int ox, int baseY, int oz) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState deepslate = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState cyanTerra = Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
        BlockState cyan = Blocks.CONCRETE.cyan().defaultBlockState();
        BlockState white = Blocks.CONCRETE.white().defaultBlockState();
        BlockState yellow = Blocks.CONCRETE.yellow().defaultBlockState();
        BlockState black = Blocks.CONCRETE.black().defaultBlockState();
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState skyGlass = Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
        BlockState smoothStone = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();

        // Clear trees/terrain and grade a neat leveled apron around the shop
        gradeSurroundings(level, ox, baseY, oz);

        // Grade the plot: clear the volume and fill gaps under it
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                for (int dy = 1; dy <= 12; dy++) {
                    set(level, ox + x, baseY + dy, oz + z, air);
                }
                for (int dy = 1; dy <= 10; dy++) {
                    BlockPos below = new BlockPos(ox + x, baseY - dy, oz + z);
                    if (level.getBlockState(below).isAir() || !level.getBlockState(below).isSolidRender()) {
                        level.setBlock(below, cobble, 3);
                    }
                }
            }
        }

        // Plaza (z 0..2) and shop floor (z 3..14)
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                BlockState floor;
                if (z < FRONT_Z) {
                    if (x >= 9 && x <= 11) {
                        floor = deepslate;
                    } else {
                        floor = ((x + z) % 4 == 0) ? deepslate : smoothStone;
                    }
                } else {
                    floor = (((x >> 1) + (z >> 1)) & 1) == 0 ? white : cyan;
                }
                set(level, ox + x, baseY, oz + z, floor);
            }
        }

        // Front wall: deepslate pillars, glass storefront, open entrance (x 9..11)
        for (int x = 0; x < WIDTH; x++) {
            boolean pillar = (x <= 1 || x == 8 || x == 12 || x >= 19);
            boolean door = (x >= 9 && x <= 11);
            if (pillar) {
                for (int y = 1; y <= 5; y++) set(level, ox + x, baseY + y, oz + FRONT_Z, tiles);
            } else if (door) {
                for (int y = 1; y <= 4; y++) set(level, ox + x, baseY + y, oz + FRONT_Z, air);
                set(level, ox + x, baseY + 5, oz + FRONT_Z, spruce);
            } else {
                set(level, ox + x, baseY + 1, oz + FRONT_Z, deepslate);
                for (int y = 2; y <= 4; y++) set(level, ox + x, baseY + y, oz + FRONT_Z, glass);
                set(level, ox + x, baseY + 5, oz + FRONT_Z, spruce);
            }
        }

        // Side walls with ribbon windows, solid back wall
        for (int z = FRONT_Z + 1; z < DEPTH; z++) {
            boolean ribbon = (z >= 6 && z <= 8) || (z >= 10 && z <= 12);
            for (int y = 1; y <= 5; y++) {
                BlockState b;
                if (y == 1) b = deepslate;
                else if (y == 5) b = spruce;
                else if (ribbon && y <= 3) b = glass;
                else b = cyanTerra;
                set(level, ox, baseY + y, oz + z, b);
                set(level, ox + WIDTH - 1, baseY + y, oz + z, b);
            }
        }
        for (int x = 1; x < WIDTH - 1; x++) {
            set(level, ox + x, baseY + 1, oz + DEPTH - 1, deepslate);
            for (int y = 2; y <= 4; y++) set(level, ox + x, baseY + y, oz + DEPTH - 1, cyanTerra);
            set(level, ox + x, baseY + 5, oz + DEPTH - 1, spruce);
        }

        // Roof (y 6): deepslate fascia at the front, spruce ceiling, skylights, froglights
        for (int x = 0; x < WIDTH; x++) {
            for (int z = FRONT_Z; z < DEPTH; z++) {
                set(level, ox + x, baseY + 6, oz + z, z == FRONT_Z ? tiles : spruce);
            }
        }
        for (int x = 4; x <= 6; x++) {
            for (int z = 6; z <= 8; z++) {
                set(level, ox + x, baseY + 6, oz + z, skyGlass);
                set(level, ox + x + 10, baseY + 6, oz + z, skyGlass);
            }
        }
        for (int lx : new int[]{3, 17}) {
            set(level, ox + lx, baseY + 6, oz + 6, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
            set(level, ox + lx, baseY + 6, oz + 11, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        }
        set(level, ox + 10, baseY + 6, oz + 11, Blocks.OCHRE_FROGLIGHT.defaultBlockState());

        // Parapet (y 7) and yellow billboard with a black accent above the entrance
        for (int x = 0; x < WIDTH; x++) {
            if (x < 6 || x > 14) set(level, ox + x, baseY + 7, oz + FRONT_Z, tiles);
            set(level, ox + x, baseY + 7, oz + DEPTH - 1, tiles);
        }
        for (int z = FRONT_Z; z < DEPTH; z++) {
            set(level, ox, baseY + 7, oz + z, tiles);
            set(level, ox + WIDTH - 1, baseY + 7, oz + z, tiles);
        }
        for (int x = 6; x <= 14; x++) {
            for (int y = 7; y <= 9; y++) set(level, ox + x, baseY + y, oz + FRONT_Z, yellow);
            set(level, ox + x, baseY + 10, oz + FRONT_Z, tiles);
        }
        for (int x = 7; x <= 13; x++) {
            if (x != 10) set(level, ox + x, baseY + 8, oz + FRONT_Z, black);
        }

        // Striped awning over the storefront
        for (int x = 2; x <= 18; x++) {
            BlockState wool = (x % 2 == 0)
                    ? Blocks.WOOL.yellow().defaultBlockState()
                    : Blocks.WOOL.white().defaultBlockState();
            set(level, ox + x, baseY + 5, oz + FRONT_Z - 1, wool);
        }

        // Outdoor props: vending machine, delivery mailbox, lamp posts
        set(level, ox + 5, baseY + 1, oz + FRONT_Z - 1,
                ModBlocks.VENDING_MACHINE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        set(level, ox + 15, baseY + 1, oz + FRONT_Z - 1,
                ModBlocks.DELIVERY_MAILBOX.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        for (int lx : new int[]{2, 18}) {
            set(level, ox + lx, baseY + 1, oz + 1, tiles);
            set(level, ox + lx, baseY + 2, oz + 1, tiles);
            set(level, ox + lx, baseY + 3, oz + 1, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }

        // Entrance carpet
        for (int x = 9; x <= 11; x++) {
            for (int z = FRONT_Z; z <= 6; z++) {
                set(level, ox + x, baseY + 1, oz + z, Blocks.CARPET.cyan().defaultBlockState());
            }
        }

        // Checkout desk with order terminals
        BlockState terminalNorth = ModBlocks.ORDER_TERMINAL.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        for (int x = 7; x <= 13; x++) {
            set(level, ox + x, baseY + 1, oz + 12, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        }
        set(level, ox + 8, baseY + 2, oz + 12, terminalNorth);
        set(level, ox + 10, baseY + 2, oz + 12, yellow);
        set(level, ox + 12, baseY + 2, oz + 12, terminalNorth);

        // Vendor counters: produce on the west, mining on the east
        BlockState counterNorth = ModBlocks.MARKET_DISPLAY_COUNTER.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        for (int x = 2; x <= 5; x++) set(level, ox + x, baseY + 1, oz + 8, counterNorth);
        for (int x = 15; x <= 18; x++) set(level, ox + x, baseY + 1, oz + 8, counterNorth);

        // Glass showcase islands
        showcase(level, ox, baseY, oz, 4, 5, Blocks.PUMPKIN.defaultBlockState());
        showcase(level, ox, baseY, oz, 15, 5, Blocks.HONEY_BLOCK.defaultBlockState());

        // Back-wall shelves and the shelf row behind the checkout
        shelf(level, ox + 2, baseY + 1, oz + 13, Direction.NORTH, Items.BREAD, Items.COOKED_BEEF, Items.APPLE);
        shelf(level, ox + 3, baseY + 1, oz + 13, Direction.NORTH, Items.APPLE, Items.MELON_SLICE, Items.SWEET_BERRIES);
        shelf(level, ox + 4, baseY + 1, oz + 13, Direction.NORTH, Items.CARROT, Items.POTATO, Items.BEETROOT);
        shelf(level, ox + 5, baseY + 1, oz + 13, Direction.NORTH, Items.PUMPKIN_PIE, Items.COOKIE, Items.CAKE);
        shelf(level, ox + 15, baseY + 1, oz + 13, Direction.NORTH, Items.IRON_INGOT, Items.COAL, Items.COPPER_INGOT);
        shelf(level, ox + 16, baseY + 1, oz + 13, Direction.NORTH, Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI);
        shelf(level, ox + 17, baseY + 1, oz + 13, Direction.NORTH, Items.DIAMOND, Items.EMERALD, Items.AMETHYST_SHARD);
        shelf(level, ox + 18, baseY + 1, oz + 13, Direction.NORTH, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.BLAZE_ROD);
        // Back-wall upper row is the Mod Corner: goods from installed mods, vanilla fallback for the rest
        refreshModShelves(level, ox, baseY, oz);

        // West wall shelves
        shelf(level, ox + 1, baseY + 1, oz + 5, Direction.EAST, Items.WHEAT, Items.CARROT, Items.POTATO);
        shelf(level, ox + 1, baseY + 1, oz + 6, Direction.EAST, Items.MELON_SLICE, Items.SWEET_BERRIES, Items.APPLE);
        shelf(level, ox + 1, baseY + 1, oz + 7, Direction.EAST, Items.BREAD, Items.BAKED_POTATO, Items.BEETROOT);
        shelf(level, ox + 1, baseY + 1, oz + 8, Direction.EAST, Items.PUMPKIN_PIE, Items.MELON, Items.APPLE);
        shelf(level, ox + 1, baseY + 1, oz + 9, Direction.EAST, Items.BREAD, Items.COOKIE, Items.CAKE);
        shelf(level, ox + 1, baseY + 1, oz + 10, Direction.EAST, Items.STONE, Items.IRON_INGOT, Items.COAL);
        shelf(level, ox + 1, baseY + 1, oz + 11, Direction.EAST, Items.COBBLESTONE, Items.IRON_INGOT, Items.COPPER_INGOT);
        shelf(level, ox + 1, baseY + 1, oz + 12, Direction.EAST, Items.OAK_LOG, Items.SPRUCE_LOG, Items.STICK);
        shelf(level, ox + 1, baseY + 1, oz + 13, Direction.EAST, Items.SAND, Items.GRAVEL, Items.FLINT);

        // East wall shelves
        shelf(level, ox + 19, baseY + 1, oz + 5, Direction.WEST, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT);
        shelf(level, ox + 19, baseY + 1, oz + 6, Direction.WEST, Items.COAL, Items.CHARCOAL, Items.FLINT);
        shelf(level, ox + 19, baseY + 1, oz + 7, Direction.WEST, Items.REDSTONE, Items.GLOWSTONE_DUST, Items.AMETHYST_SHARD);
        shelf(level, ox + 19, baseY + 1, oz + 8, Direction.WEST, Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI);
        shelf(level, ox + 19, baseY + 1, oz + 9, Direction.WEST, Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD);
        shelf(level, ox + 19, baseY + 1, oz + 10, Direction.WEST, Items.ENDER_PEARL, Items.BLAZE_ROD, Items.GHAST_TEAR);
        shelf(level, ox + 19, baseY + 1, oz + 11, Direction.WEST, Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.GHAST_TEAR);
        shelf(level, ox + 19, baseY + 1, oz + 12, Direction.WEST, Items.EXPERIENCE_BOTTLE, Items.ENDER_EYE, Items.FIRE_CHARGE);
        shelf(level, ox + 19, baseY + 1, oz + 13, Direction.WEST, Items.ANCIENT_DEBRIS, Items.NETHERITE_INGOT, Items.DIAMOND);

        applyDecor(level, ox, baseY, oz);

        // Staff
        spawnVendor(level, ox + 3.5, baseY + 1, oz + 9.5, "produce");
        spawnVendor(level, ox + 16.5, baseY + 1, oz + 9.5, "mining");
        MarketGuardGolemEntity guard = ModEntities.MARKET_GUARD_GOLEM.create(level, EntitySpawnReason.STRUCTURE);
        if (guard != null) {
            guard.setPos(ox + 6.5, baseY + 1, oz + 4.5);
            guard.setHomePos(new BlockPos(ox + 6, baseY + 1, oz + 4));
            level.addFreshEntity(guard);
        }
    }

    /** Levels the ring around the footprint: cuts hills above baseY, clears trees/plants, fills dips with dirt. */
    public static void gradeSurroundings(ServerLevel level, int ox, int baseY, int oz) {
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState paving = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int maxY = Math.min(level.getMaxY() - 1, baseY + CLEAR_HEIGHT);
        for (int x = ox - CLEAR_MARGIN; x < ox + WIDTH + CLEAR_MARGIN; x++) {
            for (int z = oz - CLEAR_MARGIN; z < oz + DEPTH + CLEAR_MARGIN; z++) {
                if (x >= ox && x < ox + WIDTH && z >= oz && z < oz + DEPTH) {
                    continue;
                }
                for (int y = baseY + 1; y <= maxY; y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    level.setBlock(pos.set(x, y, z), air, 3);
                }
                boolean sidewalk = x >= ox - 1 && x <= ox + WIDTH && z >= oz - 1 && z <= oz + DEPTH;
                boolean forecourt = x >= ox + 7 && x <= ox + 13 && z >= oz - CLEAR_MARGIN && z < oz;
                level.setBlock(pos.set(x, baseY, z), sidewalk || forecourt ? paving : grass, 3);
                for (int dy = 1; dy <= 16; dy++) {
                    BlockPos below = new BlockPos(x, baseY - dy, z);
                    if (level.getBlockState(below).isSolidRender()) {
                        break;
                    }
                    level.setBlock(below, dirt, 3);
                }
            }
        }
    }

    private static final Item[] SHOWCASE_FALLBACK = {
            Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI,
            Items.GOLDEN_APPLE, Items.AMETHYST_SHARD, Items.GOLDEN_CARROT, Items.BLAZE_ROD, Items.ENDER_PEARL,
            Items.GHAST_TEAR, Items.COAL, Items.COPPER_INGOT, Items.QUARTZ, Items.GLOWSTONE_DUST,
            Items.HONEY_BOTTLE, Items.EXPERIENCE_BOTTLE, Items.FIRE_CHARGE, Items.ENDER_EYE, Items.ANCIENT_DEBRIS
    };

    /** Refills the Mod Corner shelves with goods from installed mods; vanilla items fill any remaining slots. */
    public static void refreshModShelves(ServerLevel level, int ox, int baseY, int oz) {
        List<Item> modded = MarketCatalog.getModdedShowcaseItems(21);
        Item[] display = new Item[21];
        for (int i = 0; i < display.length; i++) {
            display[i] = i < modded.size() ? modded.get(i) : SHOWCASE_FALLBACK[i];
        }
        for (int i = 0; i < 7; i++) {
            shelf(level, ox + 7 + i, baseY + 2, oz + 13, Direction.NORTH,
                    display[i * 3], display[i * 3 + 1], display[i * 3 + 2]);
        }
    }

    /** Visual upgrade of the shop: Mod Corner panel, glowing accents, neon parapet, flower border and benches. */
    public static void applyDecor(ServerLevel level, int ox, int baseY, int oz) {
        BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState black = Blocks.CONCRETE.black().defaultBlockState();
        BlockState yellow = Blocks.CONCRETE.yellow().defaultBlockState();
        BlockState pearlescent = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        BlockState ochre = Blocks.OCHRE_FROGLIGHT.defaultBlockState();

        // Mod Corner: black panel framed in yellow on the back wall, glowing corners
        for (int x = 6; x <= 14; x++) {
            for (int y = 2; y <= 4; y++) {
                BlockState b = (x == 6 || x == 14) ? yellow : black;
                if ((x == 8 || x == 12) && y == 4) {
                    b = pearlescent;
                }
                set(level, ox + x, baseY + y, oz + DEPTH - 1, b);
            }
        }
        // Glowing door lamps and billboard corner lights
        set(level, ox + 8, baseY + 5, oz + FRONT_Z, ochre);
        set(level, ox + 12, baseY + 5, oz + FRONT_Z, ochre);
        set(level, ox + 6, baseY + 8, oz + FRONT_Z, pearlescent);
        set(level, ox + 14, baseY + 8, oz + FRONT_Z, pearlescent);

        // Checkout ceiling lights
        set(level, ox + 7, baseY + 6, oz + 12, pearlescent);
        set(level, ox + 13, baseY + 6, oz + 12, pearlescent);

        // Neon accents on the roof parapet
        for (int z = FRONT_Z; z < DEPTH; z++) {
            BlockState b = z % 3 == 0 ? yellow : tiles;
            set(level, ox, baseY + 7, oz + z, b);
            set(level, ox + WIDTH - 1, baseY + 7, oz + z, b);
        }
        for (int x = 1; x < WIDTH - 1; x++) {
            set(level, ox + x, baseY + 7, oz + DEPTH - 1, x % 5 == 0 ? yellow : tiles);
        }

        // Flower border along the plaza's front edge (entrance gap stays clear)
        BlockState[] flowers = {
                Blocks.CORNFLOWER.defaultBlockState(), Blocks.POPPY.defaultBlockState(),
                Blocks.DANDELION.defaultBlockState(), Blocks.BLUE_ORCHID.defaultBlockState(),
                Blocks.AZURE_BLUET.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState()
        };
        int fi = 0;
        for (int x = 0; x < WIDTH; x++) {
            if (x >= 8 && x <= 12) {
                continue;
            }
            set(level, ox + x, baseY + 1, oz, flowers[fi++ % flowers.length]);
        }
        // Potted azaleas at the plaza corners and spruce benches beside the lamps
        set(level, ox + 1, baseY + 1, oz + 1, Blocks.POTTED_FLOWERING_AZALEA.defaultBlockState());
        set(level, ox + WIDTH - 2, baseY + 1, oz + 1, Blocks.POTTED_FLOWERING_AZALEA.defaultBlockState());
        for (int x : new int[]{3, 4, 16, 17}) {
            set(level, ox + x, baseY + 1, oz + 1, Blocks.SPRUCE_SLAB.defaultBlockState());
        }
    }

    private static void showcase(ServerLevel level, int ox, int baseY, int oz, int x0, int z0, BlockState item) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                set(level, ox + x0 + dx, baseY + 1, oz + z0 + dz, Blocks.SPRUCE_PLANKS.defaultBlockState());
                BlockState top = (dx == 1 && dz == 1) ? item : Blocks.GLASS.defaultBlockState();
                set(level, ox + x0 + dx, baseY + 2, oz + z0 + dz, top);
            }
        }
    }

    private static void shelf(ServerLevel level, int x, int y, int z, Direction facing, Item... items) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = Blocks.SPRUCE_SHELF.defaultBlockState().setValue(ShelfBlock.FACING, facing);
        level.setBlock(pos, state, 3);
        if (level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) {
            NonNullList<ItemStack> slots = shelf.getItems();
            for (int i = 0; i < Math.min(items.length, slots.size()); i++) {
                slots.set(i, new ItemStack(items[i]));
            }
            shelf.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    private static void spawnVendor(ServerLevel level, double x, double y, double z, String dept) {
        DepartmentVendorEntity vendor = ModEntities.DEPARTMENT_VENDOR.create(level, EntitySpawnReason.STRUCTURE);
        if (vendor != null) {
            vendor.setPos(x, y, z);
            vendor.setDepartment(dept);
            level.addFreshEntity(vendor);
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 3);
    }
}
