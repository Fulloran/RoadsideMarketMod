package com.fulloran.roadsidemarket.item;

import com.fulloran.roadsidemarket.network.MarketNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class MarketPhoneItem extends Item {
    public MarketPhoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            MarketNetworking.openCatalogScreen(sp, true, "all", "phone");
        }
        return InteractionResult.SUCCESS;
    }
}
