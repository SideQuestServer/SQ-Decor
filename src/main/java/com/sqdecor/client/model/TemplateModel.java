package com.sqdecor.client.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.sqdecor.block.entity.PaintBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

public class TemplateModel extends BakedModelWrapper<BakedModel> {
    public static final int LINES_TINT = 9;

    private record Key(@Nullable BlockState state, BlockState template, @Nullable Direction side, @Nullable Object variant) {}

    private record Built(List<BakedQuad> base, List<BakedQuad> lines, List<BakedQuad> kept, List<BakedQuad> all) {}

    private static final int CACHE_SIZE = 512;
    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize() / 4;
    private static final int UV = 4;
    private static final float LIFT = 0.002f;
    private static final RenderType LINES_TYPE = RenderType.cutoutMipped();
    private static final ChunkRenderTypeSet LINES_SET = ChunkRenderTypeSet.of(LINES_TYPE);

    private static final Map<BlockState, Integer> LINE_COLORS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<SpriteContents, Integer> AVERAGE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Map<SpriteContents, Boolean> SEE_THROUGH = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private final Map<Key, Built> cache = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Key, Built> eldest) {
                    return size() > CACHE_SIZE;
                }
            });

    public TemplateModel(BakedModel original) {
        super(original);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData data, @Nullable RenderType type) {
        BlockState template = data.get(PaintBlockEntity.TEMPLATE);
        if (template == null) return super.getQuads(state, side, rand, data, type);
        Integer mask = data.get(FloorModel.MASK);
        Key key = new Key(state, template, side, mask);
        Built built = cache.get(key);
        if (built == null) {
            ModelData inner = mask == null ? ModelData.EMPTY : ModelData.builder().with(FloorModel.MASK, mask).build();
            built = build(super.getQuads(state, side, rand, inner, null), template);
            cache.put(key, built);
        }
        if (type == null) return built.all();
        boolean base = !built.base().isEmpty() && templateTypes(template, rand).contains(type);
        boolean lines = !built.lines().isEmpty() && type == LINES_TYPE;
        boolean kept = !built.kept().isEmpty() && state != null && super.getRenderTypes(state, rand, ModelData.EMPTY).contains(type);
        if (!kept) {
            if (base && lines) return built.all();
            if (base) return built.base();
            if (lines) return built.lines();
            return List.of();
        }
        if (!base && !lines) return built.kept();
        List<BakedQuad> out = new ArrayList<>(built.kept());
        if (base) out.addAll(built.base());
        if (lines) out.addAll(built.lines());
        return out;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        BlockState template = data.get(PaintBlockEntity.TEMPLATE);
        return template == null ? super.getRenderTypes(state, rand, data)
                : ChunkRenderTypeSet.union(templateTypes(template, rand), LINES_SET, super.getRenderTypes(state, rand, ModelData.EMPTY));
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState template = data.get(PaintBlockEntity.TEMPLATE);
        return template == null ? super.getParticleIcon(data) : LampBakedModel.sprite(template, Direction.UP);
    }

    public static int lineColor(BlockState template) {
        return LINE_COLORS.computeIfAbsent(template, TemplateModel::computeLineColor);
    }

    public static void clearColors() {
        LINE_COLORS.clear();
        AVERAGE.clear();
        SEE_THROUGH.clear();
    }

    private static int computeLineColor(BlockState template) {
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (Direction dir : Direction.values()) {
            int rgb = average(LampBakedModel.sprite(template, dir).contents());
            r += rgb >> 16 & 0xFF;
            g += rgb >> 8 & 0xFF;
            b += rgb & 0xFF;
            n++;
        }
        return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    private static int average(SpriteContents contents) {
        Integer known = AVERAGE.get(contents);
        if (known != null) return known;
        NativeImage image = contents.getOriginalImage();
        long r = 0, g = 0, b = 0, n = 0;
        int w = Math.min(contents.width(), image.getWidth());
        int h = Math.min(contents.height(), image.getHeight());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                if ((abgr >>> 24) < 128) continue;
                r += abgr & 0xFF;
                g += abgr >> 8 & 0xFF;
                b += abgr >> 16 & 0xFF;
                n++;
            }
        }
        int rgb = n == 0 ? 0x808080 : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
        AVERAGE.put(contents, rgb);
        return rgb;
    }

    private static ChunkRenderTypeSet templateTypes(BlockState template, RandomSource rand) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(template)
                .getRenderTypes(template, rand, ModelData.EMPTY);
    }

    @Nullable
    private static TextureAtlasSprite linesSprite(TextureAtlasSprite from) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS)
                .getSprite(from.contents().name().withSuffix(PatternLinesSource.SUFFIX));
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
    }

    private static Built build(List<BakedQuad> quads, BlockState template) {
        Map<Direction, TextureAtlasSprite> sprites = new EnumMap<>(Direction.class);
        Map<TextureAtlasSprite, TextureAtlasSprite> lineSprites = new java.util.HashMap<>();
        List<BakedQuad> base = new ArrayList<>(quads.size());
        List<BakedQuad> lines = new ArrayList<>(quads.size());
        List<BakedQuad> kept = new ArrayList<>();
        for (BakedQuad quad : quads) {
            TextureAtlasSprite from = quad.getSprite();
            if (!quad.isTinted()) {
                kept.add(quad);
                continue;
            }
            if (seeThrough(from.contents())) {
                kept.add(new BakedQuad(quad.getVertices(), LINES_TINT, quad.getDirection(), from,
                        quad.isShade(), quad.hasAmbientOcclusion()));
                continue;
            }
            TextureAtlasSprite to = sprites.computeIfAbsent(quad.getDirection(), dir -> LampBakedModel.sprite(template, dir));
            base.add(new BakedQuad(remap(quad.getVertices(), from, to, null), -1, quad.getDirection(), to,
                    quad.isShade(), quad.hasAmbientOcclusion()));
            TextureAtlasSprite line = lineSprites.computeIfAbsent(from, TemplateModel::linesSpriteOrSelf);
            if (line != from) {
                lines.add(new BakedQuad(remap(quad.getVertices(), from, line, quad.getDirection()), LINES_TINT,
                        quad.getDirection(), line, quad.isShade(), quad.hasAmbientOcclusion()));
            }
        }
        List<BakedQuad> all = new ArrayList<>(kept);
        all.addAll(base);
        all.addAll(lines);
        return new Built(List.copyOf(base), List.copyOf(lines), List.copyOf(kept), List.copyOf(all));
    }

    private static boolean seeThrough(SpriteContents contents) {
        Boolean known = SEE_THROUGH.get(contents);
        if (known != null) return known;
        NativeImage image = contents.getOriginalImage();
        int w = Math.min(contents.width(), image.getWidth());
        int h = Math.min(contents.height(), image.getHeight());
        boolean holes = false;
        for (int y = 0; y < h && !holes; y++) {
            for (int x = 0; x < w; x++) {
                if ((image.getPixelRGBA(x, y) >>> 24) < 128) {
                    holes = true;
                    break;
                }
            }
        }
        SEE_THROUGH.put(contents, holes);
        return holes;
    }

    private static TextureAtlasSprite linesSpriteOrSelf(TextureAtlasSprite from) {
        TextureAtlasSprite line = linesSprite(from);
        return line == null ? from : line;
    }

    private static int[] remap(int[] source, TextureAtlasSprite from, TextureAtlasSprite to, @Nullable Direction lift) {
        int[] vertices = source.clone();
        float du = from.getU1() - from.getU0();
        float dv = from.getV1() - from.getV0();
        for (int i = 0; i < 4; i++) {
            int at = i * STRIDE + UV;
            float u = (Float.intBitsToFloat(vertices[at]) - from.getU0()) / du;
            float v = (Float.intBitsToFloat(vertices[at + 1]) - from.getV0()) / dv;
            vertices[at] = Float.floatToRawIntBits(to.getU(u));
            vertices[at + 1] = Float.floatToRawIntBits(to.getV(v));
            if (lift != null) {
                int pos = i * STRIDE;
                vertices[pos] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[pos]) + lift.getStepX() * LIFT);
                vertices[pos + 1] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[pos + 1]) + lift.getStepY() * LIFT);
                vertices[pos + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[pos + 2]) + lift.getStepZ() * LIFT);
            }
        }
        return vertices;
    }
}
