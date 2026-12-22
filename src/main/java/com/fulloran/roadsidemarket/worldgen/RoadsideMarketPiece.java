package com.fulloran.roadsidemarket.worldgen;

import com.fulloran.roadsidemarket.economy.MarketWorldState;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import com.fulloran.roadsidemarket.entity.MarketGuardGolemEntity;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import com.fulloran.roadsidemarket.registry.ModEntities;
import com.fulloran.roadsidemarket.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

public class RoadsideMarketPiece extends StructurePiece {
    public static final int WIDTH = 29;
    public static final int HEIGHT = 13;
    public static final int DEPTH = 21;

    private static final int FRONT_Z = 4;
    private static final int BACK_Z = 19;
    private static final Direction FRONT_FACING = Direction.SOUTH;

    public RoadsideMarketPiece(int x, int y, int z, Direction orientation) {
        super(ModStructures.ROADSIDE_MARKET_PIECE, 0, makeBoundingBox(x, y, z, orientation, WIDTH, HEIGHT, DEPTH));
        setOrientation(orientation);
    }

    public RoadsideMarketPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(ModStructures.ROADSIDE_MARKET_PIECE, tag);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        MarketWorldState.get(level.getLevel()).addSecurityZone(
                MarketWorldState.SecurityZone.fromBoundingBox(this.boundingBox));

        generateAirBox(level, chunkBox, 0, 1, 0, WIDTH - 1, HEIGHT - 1, DEPTH - 1);
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                fillColumnDown(level, Blocks.COBBLESTONE.defaultBlockState(), x, -1, z, chunkBox);
                placeBlock(level, ((x + z) % 3 == 0)
                        ? Blocks.CALCITE.defaultBlockState()
                        : Blocks.GRAVEL.defaultBlockState(), x, 0, z, chunkBox);
            }
        }

        BlockState red = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        BlockState darkRed = Blocks.NETHER_BRICKS.defaultBlockState();
        BlockState cream = Blocks.CALCITE.defaultBlockState();
        BlockState white = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        BlockState redTerracotta = Blocks.DYED_TERRACOTTA.red().defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();

        // Red hipped roof and dark eaves.
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 1; z < DEPTH - 1; z++) {
                placeBlock(level, red, x, 9, z, chunkBox);
            }
        }
        for (int x = 0; x < WIDTH; x++) {
            placeBlock(level, darkRed, x, 9, 1, chunkBox);
            placeBlock(level, darkRed, x, 9, DEPTH - 2, chunkBox);
        }
        for (int z = 1; z < DEPTH - 1; z++) {
            placeBlock(level, darkRed, 0, 9, z, chunkBox);
            placeBlock(level, darkRed, WIDTH - 1, 9, z, chunkBox);
        }

        // Cream front with red lower panels.
        for (int x = 1; x < WIDTH - 1; x++) {
            for (int y = 1; y <= 7; y++) placeBlock(level, cream, x, y, FRONT_Z, chunkBox);
            placeBlock(level, redTerracotta, x, 1, FRONT_Z, chunkBox);
            placeBlock(level, redTerracotta, x, 2, FRONT_Z, chunkBox);
        }
        for (int z = FRONT_Z; z < BACK_Z; z++) {
            for (int y = 1; y <= 7; y++) {
                placeBlock(level, cream, 1, y, z, chunkBox);
                placeBlock(level, cream, WIDTH - 2, y, z, chunkBox);
            }
        }

        // Masonry pillars and wide glass storefront.
        for (int y = 3; y <= 7; y++) {
            for (int x : new int[]{2, 7, 11, 17, 22, 27}) {
                placeBlock(level, white, x, y, FRONT_Z, chunkBox);
            }
        }
        for (int x = 3; x <= 6; x++) for (int y = 3; y <= 7; y++) placeBlock(level, glass, x, y, FRONT_Z, chunkBox);
        for (int x = 8; x <= 10; x++) for (int y = 3; y <= 7; y++) placeBlock(level, glass, x, y, FRONT_Z, chunkBox);
        for (int x = 12; x <= 16; x++) for (int y = 3; y <= 7; y++) placeBlock(level, glass, x, y, FRONT_Z, chunkBox);
        for (int x = 18; x <= 21; x++) for (int y = 3; y <= 7; y++) placeBlock(level, glass, x, y, FRONT_Z, chunkBox);
        for (int x = 23; x <= 26; x++) for (int y = 3; y <= 7; y++) placeBlock(level, glass, x, y, FRONT_Z, chunkBox);

        // Central open entrance.
        for (int y = 1; y <= 7; y++) {
            placeBlock(level, Blocks.AIR.defaultBlockState(), 13, y, FRONT_Z, chunkBox);
            placeBlock(level, Blocks.AIR.defaultBlockState(), 14, y, FRONT_Z, chunkBox);
            placeBlock(level, Blocks.AIR.defaultBlockState(), 15, y, FRONT_Z, chunkBox);
            placeBlock(level, Blocks.AIR.defaultBlockState(), 16, y, FRONT_Z, chunkBox);
            placeBlock(level, white, 12, y, FRONT_Z, chunkBox);
            placeBlock(level, white, 17, y, FRONT_Z, chunkBox);
        }

        // Above-door band and cream emblem.
        for (int x = 8; x <= 20; x++) placeBlock(level, red, x, 10, 3, chunkBox);
        for (int x = 10; x <= 18; x++) placeBlock(level, darkRed, x, 11, 3, chunkBox);
        for (int x = 11; x <= 17; x++) placeBlock(level, cream, x, 12, 3, chunkBox);
        placeBlock(level, cream, 17, 11, 3, chunkBox);
        placeBlock(level, ModBlocks.MARKET_SIGN.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, FRONT_FACING), 14, 12, 2, chunkBox);

        int counterZ = 13;
        for (int x = 11; x <= 18; x++) {
            placeBlock(level, Blocks.BIRCH_PLANKS.defaultBlockState(), x, 1, counterZ, chunkBox);
            placeBlock(level, Blocks.SMOOTH_QUARTZ.defaultBlockState(), x, 2, counterZ, chunkBox);
        }
        BlockState terminal = ModBlocks.ORDER_TERMINAL.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, FRONT_FACING);
        for (int x : new int[]{13, 14, 15, 16}) {
            placeBlock(level, terminal, x, 3, counterZ, chunkBox);
        }

        BlockState counter = ModBlocks.MARKET_DISPLAY_COUNTER.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        for (int x : new int[]{4, 22}) {
            for (int z = 7; z <= 12; z += 2) {
                placeBlock(level, counter, x, 1, z, chunkBox);
            }
        }

        spawnVendor(level, chunkBox, 14, 1, counterZ + 1, "all");
        spawnGuard(level, chunkBox, 14, 1, 5);
    }

    private void spawnVendor(WorldGenLevel level, BoundingBox chunkBox, int lx, int ly, int lz, String dept) {
        BlockPos pos = getWorldPos(lx, ly, lz);
        if (!chunkBox.isInside(pos)) return;
        DepartmentVendorEntity vendor = ModEntities.DEPARTMENT_VENDOR.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (vendor != null) {
            vendor.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            vendor.setDepartment(dept);
            level.addFreshEntityWithPassengers(vendor);
        }
    }

    private void spawnGuard(WorldGenLevel level, BoundingBox chunkBox, int lx, int ly, int lz) {
        BlockPos pos = getWorldPos(lx, ly, lz);
        if (!chunkBox.isInside(pos)) return;
        MarketGuardGolemEntity guard = ModEntities.MARKET_GUARD_GOLEM.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (guard != null) {
            guard.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.addFreshEntityWithPassengers(guard);
        }
    }
}
