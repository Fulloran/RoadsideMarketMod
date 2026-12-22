package com.fulloran.roadsidemarket.worldgen;

import com.fulloran.roadsidemarket.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import java.util.Optional;

public class RoadsideMarketStructure extends Structure {
    public static final MapCodec<RoadsideMarketStructure> CODEC = simpleCodec(RoadsideMarketStructure::new);

    public RoadsideMarketStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        // Disabled duplicate chunk (0,0) structure; MarketLayout places the Roadside Market cleanly on the ground.
        return Optional.empty();
    }

    private static void generatePieces(StructurePiecesBuilder builder, GenerationContext context) {
        int x = context.chunkPos().getMinBlockX();
        int z = context.chunkPos().getMinBlockZ();
        int y = context.chunkGenerator().getFirstOccupiedHeight(
                x + RoadsideMarketPiece.WIDTH / 2,
                z + RoadsideMarketPiece.DEPTH / 2,
                Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(),
                context.randomState()
        );
        // Fixed orientation: every mall faces exactly the same way, no random mirroring/rotations.
        builder.addPiece(new RoadsideMarketPiece(x, y, z, Direction.NORTH));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.ROADSIDE_MARKET_STRUCTURE;
    }
}
