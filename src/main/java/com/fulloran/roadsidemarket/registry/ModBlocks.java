package com.fulloran.roadsidemarket.registry;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.block.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

public final class ModBlocks {
    public static final Block VENDING_MACHINE = register("vending_machine", VendingMachineBlock::new,
            BlockBehaviour.Properties.of().strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6));

    public static final Block ORDER_TERMINAL = register("order_terminal", OrderTerminalBlock::new,
            BlockBehaviour.Properties.of().strength(2.5f, 6.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7));

    public static final Block DELIVERY_MAILBOX = register("delivery_mailbox", DeliveryMailboxBlock::new,
            BlockBehaviour.Properties.of().strength(2.0f, 5.0f).sound(SoundType.METAL).noOcclusion());

    public static final Block PARCEL_CRATE = register("parcel_crate", ParcelCrateBlock::new,
            BlockBehaviour.Properties.of().strength(1.0f, 2.0f).sound(SoundType.WOOD).noOcclusion());

    public static final Block MARKET_DISPLAY_COUNTER = register("market_display_counter", MarketDisplayCounterBlock::new,
            BlockBehaviour.Properties.of().strength(2.0f, 4.0f).sound(SoundType.WOOD).noOcclusion());

    public static final Block MARKET_SIGN = register("market_sign", MarketSignBlock::new,
            BlockBehaviour.Properties.of().strength(1.5f, 3.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 12));

    private ModBlocks() {
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, RoadsideMarketMod.id(name));
        Block block = factory.apply(props.setId(key));
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    public static void init() {
    }
}
