package com.fulloran.roadsidemarket.entity;

import com.fulloran.roadsidemarket.network.MarketNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class MobileSupplierEntity extends PathfinderMob {
    private int despawnDelay = 0;
    private boolean temporaryVisit = false;

    public MobileSupplierEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        setCustomName(Component.translatable("entity.roadside_market.mobile_supplier"));
        setCustomNameVisible(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide() && player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND) {
            MarketNetworking.openCatalogScreen(sp, true, "all", "supplier");
        }
        return InteractionResult.SUCCESS;
    }

    public void setDespawnDelay(int ticks) {
        this.despawnDelay = ticks;
        this.temporaryVisit = ticks > 0;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && temporaryVisit && despawnDelay > 0) {
            despawnDelay--;
            if (despawnDelay == 0) {
                discard();
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("despawn_delay", despawnDelay);
        output.putBoolean("temporary_visit", temporaryVisit);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        despawnDelay = input.getIntOr("despawn_delay", 0);
        temporaryVisit = input.getBooleanOr("temporary_visit", false);
    }
}
