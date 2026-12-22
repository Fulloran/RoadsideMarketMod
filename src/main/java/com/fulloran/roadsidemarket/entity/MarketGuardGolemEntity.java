package com.fulloran.roadsidemarket.entity;

import com.fulloran.roadsidemarket.world.MarketSecurityHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class MarketGuardGolemEntity extends IronGolem {
    private static final double MAX_HOME_DISTANCE = 20.0;
    private static final double MAX_HOME_DISTANCE_SQR = MAX_HOME_DISTANCE * MAX_HOME_DISTANCE;
    private BlockPos homePos;

    public MarketGuardGolemEntity(EntityType<? extends IronGolem> entityType, Level level) {
        super(entityType, level);
        setPersistenceRequired();
        setPlayerCreated(false);
        setCustomName(Component.translatable("entity.roadside_market.market_guard"));
        setCustomNameVisible(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return IronGolem.createAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                // Keep the guard from climbing onto counters, desks and crates
                .add(Attributes.STEP_HEIGHT, 0.6);
    }

    public BlockPos getHomePos() {
        return homePos != null ? homePos : blockPosition();
    }

    public void setHomePos(BlockPos pos) {
        this.homePos = pos.immutable();
    }

    @Override
    public void tick() {
        if (homePos == null && !level().isClientSide() && onGround()) {
            homePos = blockPosition();
        }
        if (!level().isClientSide() && homePos != null && level() instanceof ServerLevel serverLevel) {
            double hx = homePos.getX() + 0.5;
            double hy = homePos.getY();
            double hz = homePos.getZ() + 0.5;
            LivingEntity target = getTarget();
            if (target != null && target.distanceToSqr(hx, hy, hz) > MAX_HOME_DISTANCE_SQR) {
                setTarget(null);
                getNavigation().stop();
            }
            if (distanceToSqr(hx, hy, hz) > MAX_HOME_DISTANCE_SQR) {
                setTarget(null);
                getNavigation().stop();
                setDeltaMovement(0.0, 0.0, 0.0);
                BlockPos spot = MarketSecurityHandler.findFreeGuardSpot(serverLevel, homePos, this);
                setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            }
        }
        super.tick();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (homePos != null) {
            output.putInt("GuardHomeX", homePos.getX());
            output.putInt("GuardHomeY", homePos.getY());
            output.putInt("GuardHomeZ", homePos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        int x = input.getIntOr("GuardHomeX", Integer.MIN_VALUE);
        if (x != Integer.MIN_VALUE) {
            homePos = new BlockPos(x,
                    input.getIntOr("GuardHomeY", 0),
                    input.getIntOr("GuardHomeZ", 0));
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void setTarget(LivingEntity target) {
        // IronGolem по умолчанию атакует любой Enemy в радиусе 5 блоков — включая Хранителя возмездия
        if (MarketSecurityHandler.isMarketWarden(target)) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !MarketSecurityHandler.isMarketWarden(target) && super.canAttack(target);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
