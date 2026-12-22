package com.fulloran.roadsidemarket.client.renderer;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.resources.Identifier;

public class MarketGuardRenderer extends IronGolemRenderer {
    private static final Identifier TEXTURE = RoadsideMarketMod.id("textures/entity/market_guard.png");

    public MarketGuardRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public Identifier getTextureLocation(IronGolemRenderState state) {
        return TEXTURE;
    }
}
