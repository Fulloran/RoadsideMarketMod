package com.fulloran.roadsidemarket.block;

import com.fulloran.roadsidemarket.economy.DeliveryManager;
import com.fulloran.roadsidemarket.economy.MarketWorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

public class DeliveryMailboxBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 18.5, 13.0);

    public DeliveryMailboxBlock(Properties properties) {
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl && placer instanceof ServerPlayer sp) {
            MarketWorldState stateData = MarketWorldState.get(sl);
            if (!stateData.isInSecurityZone(pos)) {
                stateData.setPlayerMailbox(sp.getUUID(), pos);
                sp.sendSystemMessage(Component.translatable("message.roadside_market.mailbox_bound", pos.getX(), pos.getY(), pos.getZ()));
            }
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl) {
            MarketWorldState.get(sl).removeMailboxAt(pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            MarketWorldState stateData = MarketWorldState.get(sl);
            if (!stateData.isInSecurityZone(pos)) {
                stateData.setPlayerMailbox(sp.getUUID(), pos);
            }
            int claimed = DeliveryManager.tryClaimReadyOrdersAt(sl, sp, pos);
            if (claimed == 0) {
                int pending = stateData.getPendingOrdersForPlayer(sp.getUUID()).size();
                sp.sendOverlayMessage(Component.translatable("message.roadside_market.mailbox_status", pending));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
