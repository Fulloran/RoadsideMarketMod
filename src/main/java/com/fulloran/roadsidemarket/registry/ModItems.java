package com.fulloran.roadsidemarket.registry;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.fulloran.roadsidemarket.item.AllInOneCatalogItem;
import com.fulloran.roadsidemarket.item.MarketPhoneItem;
import com.fulloran.roadsidemarket.item.MarketWalletItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Function;

public final class ModItems {
    public static final Item MARKET_COIN = register("market_coin", Item::new,
            new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON));

    public static final Item MARKET_WALLET = register("market_wallet", MarketWalletItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final Item MARKET_CREDIT_CARD = register("market_credit_card", Item::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final Item ALL_IN_ONE_CATALOG = register("all_in_one_catalog", AllInOneCatalogItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final Item MARKET_PHONE = register("market_phone", MarketPhoneItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final Item ORDER_RECEIPT = register("order_receipt", Item::new,
            new Item.Properties().stacksTo(16));

    public static final Item MARKET_COFFEE = register("market_coffee", Item::new,
            new Item.Properties().stacksTo(16).food(
                    new FoodProperties.Builder().nutrition(4).saturationModifier(0.6f).alwaysEdible().build(),
                    Consumables.defaultDrink().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
                            new MobEffectInstance(MobEffects.SPEED, 20 * 45, 0),
                            new MobEffectInstance(MobEffects.HASTE, 20 * 45, 0)
                    ))).build()
            ));

    public static final Item MARKET_SODA = register("market_soda", Item::new,
            new Item.Properties().stacksTo(16).food(
                    new FoodProperties.Builder().nutrition(3).saturationModifier(0.5f).alwaysEdible().build(),
                    Consumables.defaultDrink().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
                            new MobEffectInstance(MobEffects.SPEED, 20 * 40, 0),
                            new MobEffectInstance(MobEffects.JUMP_BOOST, 20 * 40, 0)
                    ))).build()
            ));

    // Block items
    public static final Item VENDING_MACHINE = registerBlockItem("vending_machine", ModBlocks.VENDING_MACHINE);
    public static final Item ORDER_TERMINAL = registerBlockItem("order_terminal", ModBlocks.ORDER_TERMINAL);
    public static final Item DELIVERY_MAILBOX = registerBlockItem("delivery_mailbox", ModBlocks.DELIVERY_MAILBOX);
    public static final Item PARCEL_CRATE = registerBlockItem("parcel_crate", ModBlocks.PARCEL_CRATE);
    public static final Item MARKET_DISPLAY_COUNTER = registerBlockItem("market_display_counter", ModBlocks.MARKET_DISPLAY_COUNTER);
    public static final Item MARKET_SIGN = registerBlockItem("market_sign", ModBlocks.MARKET_SIGN);

    public static final CreativeModeTab MARKET_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            RoadsideMarketMod.id("market_tab"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.roadside_market.market_tab"))
                    .icon(() -> new ItemStack(MARKET_COIN))
                    .displayItems((params, output) -> {
                        output.accept(MARKET_COIN);
                        output.accept(MARKET_WALLET);
                        output.accept(MARKET_CREDIT_CARD);
                        output.accept(ALL_IN_ONE_CATALOG);
                        output.accept(MARKET_PHONE);
                        output.accept(ORDER_RECEIPT);
                        output.accept(MARKET_COFFEE);
                        output.accept(MARKET_SODA);
                        output.accept(VENDING_MACHINE);
                        output.accept(ORDER_TERMINAL);
                        output.accept(DELIVERY_MAILBOX);
                        output.accept(PARCEL_CRATE);
                        output.accept(MARKET_DISPLAY_COUNTER);
                    })
                    .build()
    );

    private ModItems() {
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RoadsideMarketMod.id(name));
        Item item = factory.apply(props.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Item registerBlockItem(String name, Block block) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RoadsideMarketMod.id(name));
        Item item = new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void init() {
    }
}
