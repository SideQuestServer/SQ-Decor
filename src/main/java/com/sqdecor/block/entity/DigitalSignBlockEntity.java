package com.sqdecor.block.entity;

import java.util.ArrayList;
import java.util.List;

import com.sqdecor.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class DigitalSignBlockEntity extends BlockEntity {
    public static final int LINES = 4;
    public static final int MAX_LINE = 24;
    public static final int DEFAULT_RGB = 0xFF8020;

    private List<String> lines = blank();
    private int rgb = DEFAULT_RGB;

    public byte[][] columns;
    public List<String> columnsLines;
    public int columnsGeneration = -1;

    public DigitalSignBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DIGITAL_SIGN.get(), pos, state);
    }

    public List<String> getLines() {
        return lines;
    }

    public int getRgb() {
        return rgb;
    }

    public void set(List<String> newLines, int newRgb) {
        lines = clean(newLines);
        rgb = newRgb & 0xFFFFFF;
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private static List<String> blank() {
        List<String> out = new ArrayList<>(LINES);
        for (int i = 0; i < LINES; i++) out.add("");
        return List.copyOf(out);
    }

    public static String cleanLine(String value) {
        String filtered = StringUtil.filterText(value == null ? "" : value);
        return filtered.length() > MAX_LINE ? filtered.substring(0, MAX_LINE) : filtered;
    }

    public static List<String> clean(List<String> values) {
        List<String> out = new ArrayList<>(LINES);
        for (int i = 0; i < LINES; i++) out.add(values != null && i < values.size() ? cleanLine(values.get(i)) : "");
        return List.copyOf(out);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (String line : lines) list.add(StringTag.valueOf(line));
        tag.put("lines", list);
        tag.putInt("rgb", rgb);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ListTag list = tag.getList("lines", Tag.TAG_STRING);
        List<String> read = new ArrayList<>(LINES);
        for (int i = 0; i < list.size(); i++) read.add(list.getString(i));
        lines = clean(read);
        rgb = tag.contains("rgb") ? tag.getInt("rgb") & 0xFFFFFF : DEFAULT_RGB;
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
