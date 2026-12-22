package com.fulloran.roadsidemarket.block;

import com.fulloran.roadsidemarket.economy.CurrencyHelper;
import com.fulloran.roadsidemarket.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class VendingMachineBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(1.2, 0.0, 1.5, 14.8, 23.2, 14.5);

    public VendingMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // Quick-vend: Shift+Click cycles/buys Bread (4 coins), normal click buys Coffee (6) or Soda (5)
        boolean buySoda = player.isShiftKeyDown();
        ItemStack vendItem = buySoda ? new ItemStack(ModItems.MARKET_SODA) : new ItemStack(ModItems.MARKET_COFFEE);
        int price = buySoda ? 5 : 6;

        if (!CurrencyHelper.consumeCoins(player, price)) {
            // Fallback to bread snack if player only has 3-4 coins
            if (CurrencyHelper.consumeCoins(player, 3)) {
                CurrencyHelper.giveItemOrDrop(player, new ItemStack(Items.BREAD, 2));
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.15f);
                player.sendOverlayMessage(Component.translatable("message.roadside_market.vending_bought_snack"));
                return InteractionResult.CONSUME;
            }
            player.sendOverlayMessage(Component.translatable("message.roadside_market.vending_no_coins", price));
            return InteractionResult.CONSUME;
        }

        CurrencyHelper.giveItemOrDrop(player, vendItem);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.9f, 1.25f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.02);
        }
        player.sendOverlayMessage(Component.translatable("message.roadside_market.vending_bought", vendItem.getHoverName(), price));
        return InteractionResult.CONSUME;
    }
}
