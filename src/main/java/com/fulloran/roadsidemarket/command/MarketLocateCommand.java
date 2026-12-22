package com.fulloran.roadsidemarket.command;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.economy.MarketWorldState;
import com.fulloran.roadsidemarket.world.MarketLocator;
import com.google.common.base.Stopwatch;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.datafixers.util.Pair;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceOrTagKeyArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Optional;

/**
 * The Roadside Market is built at runtime (MarketLayout) rather than by worldgen,
 * so vanilla /locate structure cannot see it. This hook overrides the "structure"
 * branch of /locate: for the market it returns the built shop position, for every
 * other structure it mirrors vanilla locateStructure.
 */
public final class MarketLocateCommand {
    private static final DynamicCommandExceptionType ERROR_STRUCTURE_INVALID = new DynamicCommandExceptionType(
            arg -> Component.translatableEscape("commands.locate.structure.invalid", arg));
    private static final DynamicCommandExceptionType ERROR_STRUCTURE_NOT_FOUND = new DynamicCommandExceptionType(
            arg -> Component.translatableEscape("commands.locate.structure.not_found", arg));
    private static final ResourceKey<Structure> MARKET_STRUCTURE = ResourceKey.create(
            Registries.STRUCTURE, RoadsideMarketMod.id("roadside_market"));

    private MarketLocateCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("locate")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("structure")
                        .then(Commands.argument("structure",
                                        ResourceOrTagKeyArgument.resourceOrTagKey(Registries.STRUCTURE))
                                .executes(ctx -> locateStructure(ctx.getSource(),
                                        ResourceOrTagKeyArgument.getResourceOrTagKey(ctx, "structure",
                                                Registries.STRUCTURE, ERROR_STRUCTURE_INVALID))))));
    }

    private static int locateStructure(CommandSourceStack source,
                                       ResourceOrTagKeyArgument.Result<Structure> result)
            throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<? extends HolderSet.ListBacked<Structure>> holders = getHolders(result, registry);
        if (holders.isEmpty()) {
            throw ERROR_STRUCTURE_INVALID.create(result.asPrintable());
        }
        BlockPos origin = BlockPos.containing(source.getPosition());
        Stopwatch stopwatch = Stopwatch.createStarted(Util.TICKER);
        Pair<BlockPos, Holder<Structure>> found = isMarketLookup(result)
                ? locateMarket(level, registry)
                : level.getChunkSource().getGenerator().findNearestMapStructure(
                        level, holders.get(), origin, 100, false);
        stopwatch.stop();
        if (found == null) {
            throw ERROR_STRUCTURE_NOT_FOUND.create(result.asPrintable());
        }
        return LocateCommand.showLocateResult(source, result, origin, found,
                "commands.locate.structure.success", false, stopwatch.elapsed());
    }

    private static boolean isMarketLookup(ResourceOrTagKeyArgument.Result<Structure> result) {
        return result.unwrap().map(
                key -> key.equals(MARKET_STRUCTURE),
                tag -> tag.equals(MarketLocator.MARKET_STRUCTURE_TAG));
    }

    private static Pair<BlockPos, Holder<Structure>> locateMarket(ServerLevel level, Registry<Structure> registry) {
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        Optional<BlockPos> spawn = MarketWorldState.get(level).getStartMarketSpawn();
        Optional<Holder.Reference<Structure>> holder = registry.get(MARKET_STRUCTURE);
        if (spawn.isEmpty() || holder.isEmpty()) {
            return null;
        }
        return Pair.of(spawn.get(), holder.get());
    }

    private static Optional<? extends HolderSet.ListBacked<Structure>> getHolders(
            ResourceOrTagKeyArgument.Result<Structure> result, Registry<Structure> registry) {
        return result.unwrap().<Optional<? extends HolderSet.ListBacked<Structure>>>map(
                key -> registry.get(key).map(HolderSet::direct),
                tag -> registry.get(tag));
    }
}
