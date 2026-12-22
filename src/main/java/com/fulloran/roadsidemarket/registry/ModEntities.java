package com.fulloran.roadsidemarket.registry;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.entity.DepartmentVendorEntity;
import com.fulloran.roadsidemarket.entity.MarketGuardGolemEntity;
import com.fulloran.roadsidemarket.entity.MobileSupplierEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final EntityType<MobileSupplierEntity> MOBILE_SUPPLIER = register(
            "mobile_supplier",
            EntityType.Builder.of(MobileSupplierEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
    );

    public static final EntityType<DepartmentVendorEntity> DEPARTMENT_VENDOR = register(
            "department_vendor",
            EntityType.Builder.of(DepartmentVendorEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
    );

    public static final EntityType<MarketGuardGolemEntity> MARKET_GUARD_GOLEM = register(
            "market_guard_golem",
            EntityType.Builder.of(MarketGuardGolemEntity::new, MobCategory.MISC)
                    .sized(1.4f, 2.7f)
                    .clientTrackingRange(10)
    );

    private ModEntities() {
    }

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, RoadsideMarketMod.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(MOBILE_SUPPLIER, MobileSupplierEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DEPARTMENT_VENDOR, DepartmentVendorEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MARKET_GUARD_GOLEM, MarketGuardGolemEntity.createAttributes());
    }
}
