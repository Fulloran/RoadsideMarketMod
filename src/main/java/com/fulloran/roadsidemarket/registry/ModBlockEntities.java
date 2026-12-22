package com.fulloran.roadsidemarket.registry;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.block.entity.ParcelCrateBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final BlockEntityType<ParcelCrateBlockEntity> PARCEL_CRATE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            RoadsideMarketMod.id("parcel_crate"),
            FabricBlockEntityTypeBuilder.create(ParcelCrateBlockEntity::new, ModBlocks.PARCEL_CRATE).build()
    );

    private ModBlockEntities() {
    }

    public static void init() {
    }
}
