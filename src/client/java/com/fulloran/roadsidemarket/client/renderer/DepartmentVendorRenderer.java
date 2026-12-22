package com.fulloran.roadsidemarket.client.renderer;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class DepartmentVendorRenderer extends MobRenderer<DepartmentVendorEntity, VendorRenderState, VillagerModel> {
    private static final Identifier PRODUCE = RoadsideMarketMod.id("textures/entity/vendor_produce.png");
    private static final Identifier MINING = RoadsideMarketMod.id("textures/entity/vendor_mining.png");
    private static final Identifier BUILDING = RoadsideMarketMod.id("textures/entity/vendor_building.png");
    private static final Identifier RARE = RoadsideMarketMod.id("textures/entity/vendor_rare.png");
    private static final Identifier CASHIER = RoadsideMarketMod.id("textures/entity/vendor_cashier.png");

    public DepartmentVendorRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5f);
    }

    @Override
    public VendorRenderState createRenderState() {
        return new VendorRenderState();
    }

    @Override
    public void extractRenderState(DepartmentVendorEntity entity, VendorRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.isUnhappy = false;
        state.department = entity.getDepartment();
    }

    @Override
    public Identifier getTextureLocation(VendorRenderState state) {
        return switch (state.department) {
            case "produce" -> PRODUCE;
            case "mining" -> MINING;
            case "building" -> BUILDING;
            case "rare" -> RARE;
            default -> CASHIER;
        };
    }
}
