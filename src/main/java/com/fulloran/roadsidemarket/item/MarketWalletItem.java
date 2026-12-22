package com.fulloran.roadsidemarket.item;

import com.fulloran.roadsidemarket.economy.CurrencyHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

import java.util.List;

public class MarketWalletItem extends Item {
    public MarketWalletItem(Properties properties) {
        super(properties);
    }

    public static int getCoins(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return 0;
        return cd.copyTag().getIntOr("coins", 0);
    }

    public static void setCoins(ItemStack stack, int amount) {
        int clamped = Math.max(0, amount);
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = existing != null ? existing.copyTag() : new CompoundTag();
        tag.putInt("coins", clamped);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("tooltip.roadside_market.wallet.balance", clamped),
                Component.translatable("tooltip.roadside_market.wallet.hint")
        )));
    }

    public static int getMaxWithdraw() {
        return 64;
    }

    public static ItemStack findWallet(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof MarketWalletItem) {
                return stack;
            }
        }
        return null;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack wallet = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        int stored = getCoins(wallet);
        if (player.isShiftKeyDown()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer,
                        new com.fulloran.roadsidemarket.network.MarketPayloads.OpenWalletPayload(stored));
            }
            return InteractionResult.CONSUME;
        }
        int loose = CurrencyHelper.countLooseCoins(player);
        if (loose <= 0) {
            player.sendOverlayMessage(Component.translatable("message.roadside_market.wallet.check", stored));
            return InteractionResult.CONSUME;
        }
        CurrencyHelper.consumeLooseCoins(player, loose);
        setCoins(wallet, stored + loose);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85f, 1.25f);
        player.sendOverlayMessage(Component.translatable("message.roadside_market.wallet.deposited", loose, stored + loose));
        return InteractionResult.CONSUME;
    }
}
