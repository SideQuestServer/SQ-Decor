package com.sqdecor.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;
import com.sqdecor.block.entity.DigitalSignBlockEntity;
import com.sqdecor.network.DigitalSignPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;

public class DigitalSignScreen extends Screen {
    private static final int PW = 220;
    private static final int PH = 186;

    private final BlockPos pos;
    private final String[] lines = new String[DigitalSignBlockEntity.LINES];
    private int rgb;

    private final EditBox[] boxes = new EditBox[DigitalSignBlockEntity.LINES];
    private EditBox hexBox;
    private final List<int[]> swatches = new ArrayList<>();
    private int px;
    private int py;
    private boolean backgroundDrawn;

    public DigitalSignScreen(BlockPos pos, List<String> current, int rgb) {
        super(Component.translatable("gui.sqdecor.digital_sign.title"));
        this.pos = pos;
        for (int i = 0; i < lines.length; i++) lines[i] = i < current.size() ? current.get(i) : "";
        this.rgb = rgb & 0xFFFFFF;
    }

    @Override
    protected void init() {
        px = (width - PW) / 2;
        py = (height - PH) / 2;
        int x = px + 10;
        int w = PW - 20;

        for (int i = 0; i < boxes.length; i++) {
            final int index = i;
            Component label = Component.translatable("gui.sqdecor.digital_sign.line", i + 1);
            EditBox box = new EditBox(font, x, py + 20 + i * 22, w, 20, label);
            box.setMaxLength(DigitalSignBlockEntity.MAX_LINE);
            box.setHint(label);
            box.setValue(lines[i]);
            box.setResponder(v -> lines[index] = v);
            boxes[i] = addRenderableWidget(box);
        }
        setInitialFocus(boxes[0]);

        swatches.clear();
        for (int i = 0; i < 16; i++) {
            final DyeColor dye = DyeColor.byId(i);
            final int col = dye.getTextureDiffuseColor() & 0xFFFFFF;
            int sx = x + (i % 8) * 25;
            int sy = py + 121 + (i / 8) * 16;
            swatches.add(new int[]{sx, sy, col});
            addRenderableWidget(Button.builder(Component.empty(), b -> setColor(col))
                    .bounds(sx, sy, 20, 14)
                    .tooltip(Tooltip.create(Component.translatable("color.minecraft." + dye.getName())))
                    .build());
        }

        hexBox = new EditBox(font, x, py + 158, 70, 20, Component.translatable("gui.sqdecor.digital_sign.hex"));
        hexBox.setMaxLength(7);
        hexBox.setValue(hex(rgb));
        hexBox.setTooltip(Tooltip.create(Component.translatable("gui.sqdecor.digital_sign.hex")));
        hexBox.setResponder(v -> {
            Integer parsed = parse(v);
            if (parsed != null) rgb = parsed;
        });
        addRenderableWidget(hexBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.sqdecor.tuner.done"), b -> done())
                .bounds(x + 102, py + 158, 98, 20).build());
    }

    private void setColor(int col) {
        rgb = col;
        if (hexBox != null) hexBox.setValue(hex(col));
    }

    private static String hex(int col) {
        return String.format(Locale.ROOT, "#%06X", col & 0xFFFFFF);
    }

    private static Integer parse(String value) {
        String v = value.trim();
        if (v.startsWith("#")) v = v.substring(1);
        if (v.length() != 6) return null;
        try {
            return Integer.parseInt(v, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void done() {
        PacketDistributor.sendToServer(new DigitalSignPayload(pos, DigitalSignBlockEntity.clean(List.of(lines)), rgb));
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            for (int i = 0; i < boxes.length - 1; i++) {
                if (getFocused() == boxes[i]) {
                    setFocused(boxes[i + 1]);
                    return true;
                }
            }
            done();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (backgroundDrawn) return;
        backgroundDrawn = true;
        g.fill(0, 0, width, height, 0x90000000);
        g.fill(px, py, px + PW, py + PH, 0xFF2B2B2B);
        g.renderOutline(px, py, PW, PH, 0xFF8B8B8B);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backgroundDrawn = false;
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, title, px + 10, py + 7, 0xFFFFFF, true);
        g.drawString(font, Component.translatable("gui.sqdecor.digital_sign.color"), px + 10, py + 110, 0xA0A0A0, false);

        for (int[] s : swatches) {
            g.fill(s[0] + 3, s[1] + 3, s[0] + 17, s[1] + 11, 0xFF000000 | s[2]);
            if (s[2] == rgb) g.renderOutline(s[0] - 1, s[1] - 1, 22, 16, 0xFFFFFFFF);
        }
        int bx = px + 84;
        g.fill(bx, py + 162, bx + 14, py + 174, 0xFF000000 | rgb);
        g.renderOutline(bx, py + 162, 14, 12, 0xFFFFFFFF);
        int tx = px + PW - 40;
        g.fill(tx, py + 5, tx + 30, py + 17, 0xFF000000 | rgb);
        g.renderOutline(tx, py + 5, 30, 12, 0xFFFFFFFF);
    }
}
