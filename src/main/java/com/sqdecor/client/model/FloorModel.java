package com.sqdecor.client.model;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.sqdecor.block.floor.FloorBlock;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

public class FloorModel extends BakedModelWrapper<BakedModel> {
    public static final String[] VARIANTS = {"closed", "open", "horizontal", "vertical", "corners"};
    private static final int CLOSED = 0, OPEN = 1, HORIZONTAL = 2, VERTICAL = 3, CORNERS = 4;

    public static final ModelProperty<Integer> MASK = new ModelProperty<>();

    private static final int N = 1, E = 2, S = 4, W = 8, NW = 16, NE = 32, SW = 64, SE = 128;
    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize() / 4;

    private final List<List<BakedQuad>[]> tops = new ArrayList<>();
    @SuppressWarnings("unchecked")
    private final List<BakedQuad>[] cache = new List[256];

    public FloorModel(BakedModel open, BakedModel[] variants) {
        super(open);
        for (int q = 0; q < 4; q++) {
            @SuppressWarnings("unchecked")
            List<BakedQuad>[] perVariant = new List[VARIANTS.length];
            tops.add(perVariant);
        }
        RandomSource rand = RandomSource.create(0);
        for (int v = 0; v < VARIANTS.length; v++) {
            List<BakedQuad> up = variants[v].getQuads(null, Direction.UP, rand, ModelData.EMPTY, null);
            for (int q = 0; q < 4; q++) tops.get(q)[v] = new ArrayList<>();
            for (BakedQuad quad : up) tops.get(quarter(quad))[v].add(quad);
        }
    }

    private static int quarter(BakedQuad quad) {
        int[] data = quad.getVertices();
        float x = 0, z = 0;
        for (int i = 0; i < 4; i++) {
            x += Float.intBitsToFloat(data[i * STRIDE]);
            z += Float.intBitsToFloat(data[i * STRIDE + 2]);
        }
        return (x / 4 < 0.5f ? 0 : 1) + (z / 4 < 0.5f ? 0 : 2);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        int mask = 0;
        if (FloorBlock.joins(state, level, pos, pos.north())) mask |= N;
        if (FloorBlock.joins(state, level, pos, pos.east())) mask |= E;
        if (FloorBlock.joins(state, level, pos, pos.south())) mask |= S;
        if (FloorBlock.joins(state, level, pos, pos.west())) mask |= W;
        if ((mask & (N | W)) == (N | W) && FloorBlock.joins(state, level, pos, pos.north().west())) mask |= NW;
        if ((mask & (N | E)) == (N | E) && FloorBlock.joins(state, level, pos, pos.north().east())) mask |= NE;
        if ((mask & (S | W)) == (S | W) && FloorBlock.joins(state, level, pos, pos.south().west())) mask |= SW;
        if ((mask & (S | E)) == (S | E) && FloorBlock.joins(state, level, pos, pos.south().east())) mask |= SE;
        return data.derive().with(MASK, mask).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData data, @Nullable RenderType type) {
        Integer mask = data.get(MASK);
        if (side != Direction.UP || mask == null) return super.getQuads(state, side, rand, data, type);
        List<BakedQuad> quads = cache[mask];
        if (quads == null) {
            quads = new ArrayList<>(4);
            quads.addAll(tops.get(0)[variant(mask, N, W, NW)]);
            quads.addAll(tops.get(1)[variant(mask, N, E, NE)]);
            quads.addAll(tops.get(2)[variant(mask, S, W, SW)]);
            quads.addAll(tops.get(3)[variant(mask, S, E, SE)]);
            quads = List.copyOf(quads);
            cache[mask] = quads;
        }
        return quads;
    }

    private static int variant(int mask, int a, int b, int diagonal) {
        boolean ja = (mask & a) != 0, jb = (mask & b) != 0;
        if (ja && jb) return (mask & diagonal) != 0 ? CLOSED : CORNERS;
        if (jb) return HORIZONTAL;
        if (ja) return VERTICAL;
        return OPEN;
    }
}
