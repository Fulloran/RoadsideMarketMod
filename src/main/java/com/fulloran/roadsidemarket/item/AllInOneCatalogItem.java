package com.fulloran.roadsidemarket.item;

import com.fulloran.roadsidemarket.network.MarketNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class AllInOneCatalogItem extends Item {
    public AllInOneCatalogItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            // Catalog item opens in browse/deals/order-status mode anywhere in the world
            // (trading requires a Mobile Supplier, Department Clerk, or Order Terminal)
            MarketNetworking.openCatalogScreen(sp, false, "all", "catalog");
        }
        return InteractionResult.SUCCESS;
    }
}
