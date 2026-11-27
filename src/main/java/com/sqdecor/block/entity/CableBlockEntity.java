package com.sqdecor.block.entity;

import java.util.ArrayList;
import java.util.List;

import com.sqdecor.block.cable.CableBlock;
import com.sqdecor.registry.ModBlockEntities;
import com.sqdecor.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CableBlockEntity extends BlockEntity {
    public static final int MAX_WIRES = 3;

    private final DyeColor[] colors = {DyeColor.WHITE, DyeColor.WHITE, DyeColor.WHITE};
    private int next;

    public CableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABLE.get(), pos, state);
    }

    public int wires() {
        return getBlockState().getBlock() instanceof CableBlock cable ? cable.wires() : 1;
    }

    public DyeColor color(int wire) {
        return colors[Math.max(0, Math.min(MAX_WIRES - 1, wire))];
    }

    public int paintNext(DyeColor color) {
        int wires = wires();
        int wire = Math.floorMod(next, wires);
        colors[wire] = color;
        next = (wire + 1) % wires;
        changed();
        return wire;
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    private List<DyeColor> list() {
        List<DyeColor> out = new ArrayList<>(MAX_WIRES);
        for (DyeColor c : colors) out.add(c);
        return out;
    }

    private boolean allWhite() {
        for (DyeColor c : colors) if (c != DyeColor.WHITE) return false;
        return true;
    }

    private void read(List<DyeColor> list) {
        for (int i = 0; i < MAX_WIRES; i++) colors[i] = i < list.size() ? list.get(i) : DyeColor.WHITE;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        int[] ids = new int[MAX_WIRES];
        for (int i = 0; i < MAX_WIRES; i++) ids[i] = colors[i].getId();
        tag.putIntArray("colors", ids);
        tag.putInt("next", next);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] ids = tag.getIntArray("colors");
        for (int i = 0; i < MAX_WIRES; i++) colors[i] = i < ids.length ? DyeColor.byId(ids[i]) : DyeColor.WHITE;
        next = tag.getInt("next");
        if (level != null && level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 0);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!allWhite()) components.set(ModDataComponents.CABLE_COLORS.get(), list());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        List<DyeColor> list = input.get(ModDataComponents.CABLE_COLORS.get());
        if (list != null) read(list);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("colors");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
