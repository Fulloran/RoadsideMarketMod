package com.fulloran.roadsidemarket.registry;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.worldgen.RoadsideMarketPiece;
import com.fulloran.roadsidemarket.worldgen.RoadsideMarketStructure;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class ModStructures {
    public static final StructureType<RoadsideMarketStructure> ROADSIDE_MARKET_STRUCTURE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            RoadsideMarketMod.id("roadside_market"),
            () -> RoadsideMarketStructure.CODEC
    );

    public static final StructurePieceType ROADSIDE_MARKET_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            RoadsideMarketMod.id("roadside_market_piece"),
            (StructurePieceType.ContextlessType) tag -> new RoadsideMarketPiece(null, tag)
    );

    private ModStructures() {
    }

    public static void init() {
    }
}
