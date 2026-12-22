package com.fulloran.roadsidemarket.block.entity;

import com.fulloran.roadsidemarket.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

public class ParcelCrateBlockEntity extends BlockEntity {
    private String ownerUuid = "";
    private String orderId = "";
    private final List<ItemStack> contents = new ArrayList<>();

    public ParcelCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PARCEL_CRATE, pos, state);
    }

    public void setParcelData(String ownerUuid, String orderId, List<ItemStack> items) {
        this.ownerUuid = ownerUuid;
        this.orderId = orderId;
        this.contents.clear();
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                this.contents.add(s.copy());
            }
        }
        setChanged();
    }

    public String getOwnerUuid() {
        return ownerUuid;
    }

    public String getOrderId() {
        return orderId;
    }

    public List<ItemStack> getContents() {
        return contents;
    }

    public void clearContents() {
        contents.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("owner_uuid", ownerUuid);
        output.putString("order_id", orderId);
        var list = output.list("items", ItemStack.CODEC);
        for (ItemStack stack : contents) {
            if (!stack.isEmpty()) {
                list.add(stack);
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        ownerUuid = input.getStringOr("owner_uuid", "");
        orderId = input.getStringOr("order_id", "");
        contents.clear();
        for (ItemStack stack : input.listOrEmpty("items", ItemStack.CODEC)) {
            if (!stack.isEmpty()) {
                contents.add(stack);
            }
        }
    }
}
