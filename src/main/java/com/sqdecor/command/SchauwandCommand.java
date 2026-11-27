package com.sqdecor.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.sqdecor.SQDecor;
import com.sqdecor.block.lamp.HangLampBlock;
import com.sqdecor.block.lamp.LampBlock;
import com.sqdecor.block.lamp.TallShelfBlock;
import com.sqdecor.block.lamp.WallLampBlock;
import com.sqdecor.registry.ModItems;
import com.sqdecor.registry.TabGroups;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SchauwandCommand {
    private SchauwandCommand() {}

    private static final int STEP = 3;
    private static final int DEPTH = 4;
    private static final int DEFAULT_ROWS = 5;
    private static final int PATTERN_W = 2;
    private static final int PATTERN_H = 3;
    private static final String TAG = "sqdecor_schauwand";

    private static final BlockState FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState BACK = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState DIVIDER = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState CAP = Blocks.POLISHED_ANDESITE.defaultBlockState();
    private static final BlockState PEDESTAL = Blocks.POLISHED_ANDESITE.defaultBlockState();

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sqdecor")
                .then(Commands.literal("schauwand")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> build(ctx.getSource(), DEFAULT_ROWS))
                        .then(Commands.argument("reihen", IntegerArgumentType.integer(1, 12))
                                .executes(ctx -> build(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "reihen"))))));
    }

    private record Layout(BlockPos origin, Direction look, Direction right, int floorY) {
        BlockPos at(int x, int y, int d) {
            return origin.relative(right, x).relative(look, d).atY(floorY + y);
        }

        Vec3 center(int x, int y, int d) {
            return Vec3.atCenterOf(at(x, y, d));
        }
    }

    private static int build(CommandSourceStack source, int rows) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = source.getLevel();
        Direction look = player.getDirection();
        Layout layout = new Layout(player.blockPosition(), look, look.getClockWise(), player.blockPosition().getY() - 1);

        Map<String, List<BlockItem>> groups = collect();
        int width = 0;
        for (List<BlockItem> items : groups.values()) width += 1 + columns(items.size(), rows) * STEP;
        width += 1;

        int back = DEPTH + 2;
        int slot = DEPTH + 1;
        int top = rows * STEP + 2;

        List<BlockState> patterns = patternBlocks(level, layout.origin());

        run(source, "kill @e[type=minecraft:text_display,tag=" + TAG + "]");

        for (int x = -1; x <= width; x++) {
            for (int d = 1; d <= back; d++) {
                level.setBlock(layout.at(x, 0, d), FLOOR, Block.UPDATE_CLIENTS);
                for (int y = 1; y <= top + 3; y++) {
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (d == back && y <= top) state = y == top ? CAP : pattern(patterns, x, y);
                    level.setBlock(layout.at(x, y, d), state, Block.UPDATE_CLIENTS);
                }
            }
        }

        int x = 0;
        int placed = 0;
        int failed = 0;
        for (Map.Entry<String, List<BlockItem>> group : groups.entrySet()) {
            for (int y = 1; y < top; y++) level.setBlock(layout.at(x, y, back), DIVIDER, Block.UPDATE_CLIENTS);
            Vec3 head = layout.center(x + 2, top - 1, slot).relative(look.getOpposite(), 0.3);
            label(source, head, "item.sqdecor.header_" + group.getKey(), 1.0f);

            List<BlockItem> items = group.getValue();
            for (int i = 0; i < items.size(); i++) {
                int col = i / rows;
                int row = rows - 1 - (i % rows);
                int cx = x + 2 + col * STEP;
                int cy = 2 + row * STEP;
                try {
                    place(level, player, layout, items.get(i), cx, cy, slot, back);
                    placed++;
                } catch (RuntimeException e) {
                    failed++;
                    SQDecor.LOGGER.warn("Schauwand: {} konnte nicht gesetzt werden", BuiltInRegistries.ITEM.getKey(items.get(i)), e);
                }
                Vec3 text = layout.center(cx, cy - 1, slot).relative(look.getOpposite(), 0.6).add(0, -0.15, 0);
                label(source, text, items.get(i).getDescriptionId(), 0.4f);
            }
            x += 1 + columns(items.size(), rows) * STEP;
        }
        for (int y = 1; y < top; y++) level.setBlock(layout.at(x, y, back), DIVIDER, Block.UPDATE_CLIENTS);

        int total = placed;
        int groupCount = groups.size();
        int length = width;
        int errors = failed;
        source.sendSuccess(() -> Component.literal("Schauwand gebaut: " + total + " Blöcke in " + groupCount
                + " Gruppen, " + length + " Blöcke lang" + (errors > 0 ? ", " + errors + " Fehler (siehe Log)" : "") + "."), true);
        return total;
    }

    private static BlockState pattern(List<BlockState> patterns, int x, int y) {
        if (patterns.isEmpty()) return BACK;
        int px = Math.floorDiv(x, PATTERN_W);
        int py = Math.floorDiv(y - 1, PATTERN_H);
        return patterns.get(Math.floorMod(px + py * 5, patterns.size()));
    }

    private static List<BlockState> patternBlocks(ServerLevel level, BlockPos pos) {
        List<BlockState> list = new ArrayList<>();
        Set<Block> seen = new LinkedHashSet<>();
        ModItems.ITEMS.getEntries().forEach(entry -> {
            if (!(entry.get() instanceof BlockItem item) || !seen.add(item.getBlock())) return;
            BlockState state = item.getBlock().defaultBlockState();
            if (item.getBlock() instanceof LampBlock) return;
            if (state.canOcclude() && state.isCollisionShapeFullBlock(level, pos)) list.add(state);
        });
        return list;
    }

    private static int columns(int count, int rows) {
        return (count + rows - 1) / rows;
    }

    private static Map<String, List<BlockItem>> collect() {
        Map<String, List<BlockItem>> byGroup = new LinkedHashMap<>();
        for (TabGroups.Group group : TabGroups.GROUPS) byGroup.put(group.id(), new ArrayList<>());
        Set<Item> seen = new LinkedHashSet<>();
        ModItems.ITEMS.getEntries().forEach(entry -> {
            Item item = entry.get();
            if (!(item instanceof BlockItem blockItem) || TabGroups.isLayoutItem(item) || !seen.add(item)) return;
            byGroup.get(TabGroups.groupOf(item)).add(blockItem);
        });
        byGroup.values().removeIf(List::isEmpty);
        return byGroup;
    }

    private static void place(ServerLevel level, ServerPlayer player, Layout layout, BlockItem item,
                              int x, int y, int slotDepth, int backDepth) {
        Block block = item.getBlock();
        ItemStack stack = new ItemStack(item);
        BlockPos slot = layout.at(x, y, slotDepth);
        BlockPos below = slot.below();
        BlockPos wall = layout.at(x, y, backDepth);
        Direction look = layout.look();

        if (block instanceof HangLampBlock) level.setBlock(slot.above(2), PEDESTAL, Block.UPDATE_CLIENTS);

        BlockState state = null;
        if (!standsOnFloor(block, level, slot)) {
            Direction face = look.getOpposite();
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(wall).relative(face, 0.5), face, wall, false);
            state = block.getStateForPlacement(new Place(level, stack, hit, look));
            if (state != null && !state.canSurvive(level, slot)) state = null;
        }
        if (state == null) {
            level.setBlock(below, PEDESTAL, Block.UPDATE_CLIENTS);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).relative(Direction.UP, 0.5), Direction.UP, below, false);
            state = block.getStateForPlacement(new Place(level, stack, hit, look));
            if (state == null) state = block.defaultBlockState();
        }
        level.setBlock(slot, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, slot, level.getBlockState(slot), player, stack);
    }

    private static boolean standsOnFloor(Block block, Level level, BlockPos pos) {
        if (block instanceof TallShelfBlock) return true;
        if (block instanceof WallLampBlock) return false;
        if (block instanceof LampBlock lamp) {
            double height = lamp.defaultBlockState().getShape(level, pos).max(Direction.Axis.Y);
            return height > 5.0 / 16.0;
        }
        return false;
    }

    private static void label(CommandSourceStack source, Vec3 pos, String key, float scale) {
        String s = String.format(Locale.ROOT, "%.1ff", scale);
        run(source, String.format(Locale.ROOT,
                "summon minecraft:text_display %.3f %.3f %.3f {Tags:[\"%s\"],billboard:\"vertical\","
                        + "text:'{\"translate\":\"%s\"}',transformation:{left_rotation:[0f,0f,0f,1f],"
                        + "right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[%s,%s,%s]}}",
                pos.x, pos.y, pos.z, TAG, key, s, s, s));
    }

    private static void run(CommandSourceStack source, String command) {
        CommandSourceStack quiet = source.withSuppressedOutput().withPermission(4);
        source.getServer().getCommands().performPrefixedCommand(quiet, command);
    }

    private static final class Place extends BlockPlaceContext {
        private final Direction look;

        Place(Level level, ItemStack stack, BlockHitResult hit, Direction look) {
            super(level, null, InteractionHand.MAIN_HAND, stack, hit);
            this.look = look;
        }

        @Override
        public Direction getHorizontalDirection() {
            return look;
        }

        @Override
        public Direction getNearestLookingDirection() {
            return look;
        }

        @Override
        public Direction getNearestLookingVerticalDirection() {
            return Direction.DOWN;
        }

        @Override
        public Direction[] getNearestLookingDirections() {
            return new Direction[]{look, Direction.DOWN, look.getClockWise(), look.getCounterClockWise(),
                    Direction.UP, look.getOpposite()};
        }

        @Override
        public float getRotation() {
            return look.toYRot();
        }

        @Override
        public boolean isSecondaryUseActive() {
            return false;
        }
    }
}
