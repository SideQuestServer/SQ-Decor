package com.sqdecor.block.floor;

import com.sqdecor.block.entity.PaintBlockEntity;
import com.sqdecor.block.industrial.Industrial;
import com.sqdecor.block.industrial.PaintedBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

public class FloorBlock extends Block implements PaintedBlock {
    public FloorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(Industrial.COLOR, DyeColor.WHITE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Industrial.COLOR);
    }

    public static boolean joins(BlockState state, BlockAndTintGetter level, BlockPos pos, BlockPos other) {
        BlockState neighbour = level.getBlockState(other);
        return neighbour.getBlock() == state.getBlock()
                && neighbour.getValue(Industrial.COLOR) == state.getValue(Industrial.COLOR)
                && template(level, other) == template(level, pos);
    }

    @Nullable
    private static BlockState template(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PaintBlockEntity be ? be.template() : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult result = Industrial.dye(state, level, pos, stack);
        return result != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION ? result
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return Industrial.pick(state, level, pos);
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state,
            net.minecraft.world.level.storage.loot.LootParams.Builder builder) {
        return Industrial.withPaint(super.getDrops(state, builder), builder);
    }
}
