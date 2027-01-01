package com.deeperslate.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Torches without a flame. Flint and steel or a burning torch lights them again. */
public final class SnuffedTorches {
    private SnuffedTorches() {}

    private static InteractionResult light(Level level, BlockPos pos, Player player, InteractionHand hand, BlockState lit) {
        ItemStack stack = player.getItemInHand(hand);
        boolean steel = stack.is(Items.FLINT_AND_STEEL);
        if (!steel && !stack.is(Items.TORCH) && !stack.is(Items.SOUL_TORCH) && !stack.is(Items.FIRE_CHARGE)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (Hush.isSilent(server, pos)) {
            // The flame dies at once.
            level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.8F);
            return InteractionResult.CONSUME;
        }
        if (!SnuffedLights.of(server).relight(server, pos)) level.setBlock(pos, lit, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
        if (steel) stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return InteractionResult.CONSUME;
    }

    public static class Standing extends TorchBlock {
        public Standing(Properties properties) {
            super(properties, ParticleTypes.SMOKE);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return light(level, pos, player, hand, Blocks.TORCH.defaultBlockState());
        }
    }

    public static class OnWall extends WallTorchBlock {
        public OnWall(Properties properties) {
            super(properties, ParticleTypes.SMOKE);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            return light(level, pos, player, hand, Blocks.WALL_TORCH.defaultBlockState().setValue(FACING, state.getValue(FACING)));
        }
    }
}
