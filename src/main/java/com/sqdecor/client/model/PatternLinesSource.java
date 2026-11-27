package com.sqdecor.client.model;

import java.util.Arrays;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqdecor.SQDecor;

import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

public record PatternLinesSource(String source) implements SpriteSource {
    public static final MapCodec<PatternLinesSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("source").forGetter(PatternLinesSource::source)).apply(i, PatternLinesSource::new));
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static final ResourceLocation ID = SQDecor.id("pattern_lines");
    public static final String SUFFIX = "_lines";

    private static final float THRESHOLD = 0.9f;

    @Override
    public void run(ResourceManager manager, SpriteSource.Output output) {
        FileToIdConverter files = new FileToIdConverter("textures/" + source, ".png");
        files.listMatchingResources(manager).forEach((file, resource) -> {
            if (!SQDecor.MODID.equals(file.getNamespace())) return;
            ResourceLocation id = files.fileToId(file).withPrefix(source + "/").withSuffix(SUFFIX);
            output.add(id, loader -> loader.loadSprite(id, resource,
                    (name, frame, image, meta) -> new SpriteContents(name, frame, lines(image), meta)));
        });
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }

    private static NativeImage lines(NativeImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] lum = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                lum[y * w + x] = luminance(image.getPixelRGBA(x, y));
            }
        }
        int[] sorted = lum.clone();
        Arrays.sort(sorted);
        int fill = Math.max(1, sorted[sorted.length / 2]);
        NativeImage out = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int pixel = image.getPixelRGBA(x, y);
                int v = lum[y * w + x];
                if ((pixel >>> 24) < 128 || v >= fill * THRESHOLD) {
                    out.setPixelRGBA(x, y, 0);
                    continue;
                }
                int g = Math.min(255, Math.round(255f * v / fill));
                out.setPixelRGBA(x, y, 0xFF000000 | g << 16 | g << 8 | g);
            }
        }
        image.close();
        return out;
    }

    private static int luminance(int abgr) {
        int r = abgr & 0xFF;
        int g = abgr >> 8 & 0xFF;
        int b = abgr >> 16 & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000;
    }
}
