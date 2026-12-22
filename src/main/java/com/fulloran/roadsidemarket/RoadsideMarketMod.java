package com.fulloran.roadsidemarket;

import com.fulloran.roadsidemarket.command.MarketLocateCommand;
import com.fulloran.roadsidemarket.economy.DeliveryManager;
import com.fulloran.roadsidemarket.economy.MarketWorldState;
import com.fulloran.roadsidemarket.network.MarketNetworking;
import com.fulloran.roadsidemarket.registry.ModBlockEntities;
import com.fulloran.roadsidemarket.registry.ModBlocks;
import com.fulloran.roadsidemarket.registry.ModEntities;
import com.fulloran.roadsidemarket.registry.ModItems;
import com.fulloran.roadsidemarket.registry.ModStructures;
import com.fulloran.roadsidemarket.world.MarketLayout;
import com.fulloran.roadsidemarket.world.MarketLocator;
import com.fulloran.roadsidemarket.world.MarketSecurityHandler;
import com.fulloran.roadsidemarket.world.MobileSupplierSpawner;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RoadsideMarketMod implements ModInitializer {
	public static final String MOD_ID = "roadside_market";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		RoadsideMarketConfig.load();
		ModBlocks.init();
		ModBlockEntities.init();
		ModItems.init();
		ModEntities.init();
		ModStructures.init();

		MarketNetworking.registerPayloadsAndServerHandlers();
		MarketSecurityHandler.register();
		MobileSupplierSpawner.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				MarketLocateCommand.register(dispatcher));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			DeliveryManager.tickDeliveries(server.overworld());
			MarketSecurityHandler.tick(server);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				repairVitals(player);
			}
		});

		ServerPlayerEvents.JOIN.register(player -> {
			repairVitals(player);
			net.minecraft.server.level.ServerLevel level =
					(net.minecraft.server.level.ServerLevel) player.level();
			MarketSecurityHandler.onPlayerJoin(level);
			BlockPos mall = MarketLocator.find(level,
					player.blockPosition());
			MarketWorldState state = MarketWorldState.get(level);
			MarketLayout.Built built = MarketLayout.ensure(level, state, player.blockPosition());
			// Only bring the player to the market while the world's respawn point is not inside it yet
			if (RoadsideMarketConfig.teleportToMarketOnFirstJoin
					&& !state.isInSecurityZone(level.getServer().getRespawnData().pos())) {
				BlockPos marketSpawn = state.getStartMarketSpawn().orElse(null);
				if (marketSpawn == null && mall != null) {
					marketSpawn = mall.offset(10, 1, 9);
				}
				if (marketSpawn != null) {
					player.snapTo(marketSpawn.getX() + 0.5, marketSpawn.getY(), marketSpawn.getZ() + 0.5,
							180.0f, player.getXRot());
					if (RoadsideMarketConfig.overrideWorldSpawn) {
						level.getServer().setRespawnData(LevelData.RespawnData.of(
								Level.OVERWORLD, marketSpawn, 180.0f, player.getXRot()));
					}
				}
			}
			if (built.migrated() && built.startSpawn() != null) {
				player.sendSystemMessage(Component.translatable(
						"message.roadside_market.layout_single_shop",
						built.startSpawn().getX(), built.startSpawn().getZ()));
			}
			if (mall != null) {
				player.sendSystemMessage(Component.translatable(
						"message.roadside_market.welcome_locator", mall.getX(), mall.getZ()));
			}
		});

		LOGGER.info("Roadside Market initialized.");
	}

	// Overflow damage against absorption can leave NaN Health/Absorption, making the player unkillable
	private static void repairVitals(ServerPlayer player) {
		if (!Float.isFinite(player.getHealth())) {
			player.setHealth(player.getMaxHealth());
		}
		if (!Float.isFinite(player.getAbsorptionAmount())) {
			player.setAbsorptionAmount(0.0f);
		}
	}
}
