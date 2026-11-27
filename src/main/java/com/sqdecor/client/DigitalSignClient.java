package com.sqdecor.client;

import com.sqdecor.block.entity.DigitalSignBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class DigitalSignClient {
    private DigitalSignClient() {}

    public static void open(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pos) instanceof DigitalSignBlockEntity be) {
            mc.setScreen(new DigitalSignScreen(pos, be.getLines(), be.getRgb()));
        }
    }
}
