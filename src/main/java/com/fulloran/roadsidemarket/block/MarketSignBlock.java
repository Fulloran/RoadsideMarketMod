package com.fulloran.roadsidemarket.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MarketSignBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape NORTH_SHAPE = Block.box(0.5, 2.0, 11.0, 15.5, 14.0, 16.0);
    private static final VoxelShape SOUTH_SHAPE = Block.box(0.5, 2.0, 0.0, 15.5, 14.0, 5.0);
    private static final VoxelShape EAST_SHAPE = Block.box(0.0, 2.0, 0.5, 5.0, 14.0, 15.5);
    private static final VoxelShape WEST_SHAPE = Block.box(11.0, 2.0, 0.5, 16.0, 14.0, 15.5);

    public MarketSignBlock(Properties properties) {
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
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH_SHAPE;
            case EAST -> EAST_SHAPE;
            case WEST -> WEST_SHAPE;
            default -> NORTH_SHAPE;
        };
    }
}
