package com.sqdecor.client.render;

import com.sqdecor.client.PerfProbe;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqdecor.SQDecor;
import com.sqdecor.block.entity.DigitalSignBlockEntity;
import com.sqdecor.block.sign.DigitalSignBlock;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public class DigitalSignRenderer implements BlockEntityRenderer<DigitalSignBlockEntity> {
    private static final ResourceLocation DOT = SQDecor.id("textures/misc/marquee_dot.png");
    private static final int LINE_DOTS = MarqueeFont.ROWS + 1;
    private static final float AREA = 13 / 16f;
    private static final float Z = 15 / 16f - 0.004f;

    public DigitalSignRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(DigitalSignBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long t = PerfProbe.clock();
        draw(be, partialTick, pose, buffers, light, overlay);
        PerfProbe.add(PerfProbe.SIGN, t);
    }

    private void draw(DigitalSignBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || LateBuffers.shadowPass()) return;
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof DigitalSignBlock)) return;
        if (Occlusion.hidden(be, getRenderBoundingBox(be))) return;

        byte[][] lines = columns(be);
        int count = 0;
        int widest = 1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length > 0) {
                count = i + 1;
                widest = Math.max(widest, lines[i].length);
            }
        }
        if (count == 0) return;

        float dot = Math.min(AREA / (count * LINE_DOTS - 1), AREA / widest);
        float top = 0.5f + (count * LINE_DOTS - 1) * dot / 2;

        int rgb = be.getRgb();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        Direction facing = state.getValue(DigitalSignBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(((int) facing.toYRot() + 180) % 360)));
        pose.translate(-0.5, 0, -0.5);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(DOT));
        PoseStack.Pose last = pose.last();
        for (int line = 0; line < count; line++) {
            byte[] columns = lines[line];
            float right = 0.5f + columns.length * dot / 2;
            float lineTop = top - line * LINE_DOTS * dot;
            for (int c = 0; c < columns.length; c++) {
                int bits = columns[c];
                if (bits == 0) continue;
                float x2 = right - c * dot;
                float x1 = x2 - dot;
                for (int row = 0; row < MarqueeFont.ROWS; row++) {
                    if ((bits & (1 << row)) == 0) continue;
                    float y2 = lineTop - row * dot;
                    dot(buffer, last, x1, y2 - dot, x2, y2, r, g, b);
                }
            }
        }
        pose.popPose();
    }

    private static void dot(VertexConsumer buffer, PoseStack.Pose pose, float x1, float y1, float x2, float y2, int r, int g, int b) {
        vertex(buffer, pose, x2, y2, 0, 0, r, g, b);
        vertex(buffer, pose, x2, y1, 0, 1, r, g, b);
        vertex(buffer, pose, x1, y1, 1, 1, r, g, b);
        vertex(buffer, pose, x1, y2, 1, 0, r, g, b);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v, int r, int g, int b) {
        buffer.addVertex(pose, x, y, Z)
                .setColor(r, g, b, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 0, -1);
    }

    private static byte[][] columns(DigitalSignBlockEntity be) {
        List<String> lines = be.getLines();
        if (be.columns == null || !lines.equals(be.columnsLines) || be.columnsGeneration != MarqueeFont.generation()) {
            byte[][] out = new byte[lines.size()][];
            for (int i = 0; i < out.length; i++) {
                byte[] cols = MarqueeFont.columns(lines.get(i).strip());
                int end = cols.length;
                while (end > 0 && cols[end - 1] == 0) end--;
                out[i] = end == cols.length ? cols : java.util.Arrays.copyOf(cols, end);
            }
            be.columns = out;
            be.columnsLines = lines;
            be.columnsGeneration = MarqueeFont.generation();
        }
        return be.columns;
    }

    @Override
    public int getViewDistance() {
        return com.sqdecor.client.ClientConfig.SCREEN_VIEW_DISTANCE.get();
    }
}
