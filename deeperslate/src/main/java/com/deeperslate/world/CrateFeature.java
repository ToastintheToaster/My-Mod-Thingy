package com.deeperslate.world;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Supply crates against the wall of low, narrow passages, mineshafts included. Never in open caves. */
public class CrateFeature extends Feature<NoneFeatureConfiguration> {
    private static final TagKey<Block> CAVE_ROCK = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "cave_rock"));
    private static final int LOW = 4;
    private static final int NARROW = 4;
    private static final int LONG = 6;
    private static final int LOOK = 8;

    public CrateFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (random.nextDouble() >= Config.CRATES.get()) return false;
        BlockPos spot = floorNear(level, context.origin());
        if (spot == null || !isLow(level, spot)) return false;
        int alongX = 1 + reach(level, spot, Direction.EAST) + reach(level, spot, Direction.WEST);
        int alongZ = 1 + reach(level, spot, Direction.NORTH) + reach(level, spot, Direction.SOUTH);
        int width = Math.min(alongX, alongZ);
        // At least one block stays free to walk past.
        if (width < 2 || width > NARROW || Math.max(alongX, alongZ) < LONG) return false;
        Direction side = Direction.fromAxisAndDirection(alongX < alongZ ? Direction.Axis.X : Direction.Axis.Z,
                random.nextBoolean() ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        spot = spot.relative(side, reach(level, spot, side));
        for (int i = 0; i < 2 && open(level.getBlockState(spot.below())); i++) spot = spot.below();
        if (!isFloor(level, spot.below())) return false;
        level.setBlock(spot, Deeperslate.CRATE.get().defaultBlockState(), 2);
        return true;
    }

    private static BlockPos floorNear(WorldGenLevel level, BlockPos from) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < 12 && !open(level.getBlockState(pos)); i++) pos.move(Direction.UP);
        if (!open(level.getBlockState(pos))) return null;
        for (int i = 0; i < 12; i++) {
            if (!open(level.getBlockState(pos.below()))) return isFloor(level, pos.below()) ? pos.immutable() : null;
            pos.move(Direction.DOWN);
        }
        return null;
    }

    private static boolean isLow(WorldGenLevel level, BlockPos floor) {
        if (!open(level.getBlockState(floor.above()))) return false;
        for (int i = 2; i <= LOW; i++) if (!open(level.getBlockState(floor.above(i)))) return true;
        return false;
    }

    private static int reach(WorldGenLevel level, BlockPos from, Direction way) {
        for (int i = 1; i <= LOOK; i++) if (!open(level.getBlockState(from.relative(way, i)))) return i - 1;
        return LOOK;
    }

    private static boolean isFloor(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return (state.is(CAVE_ROCK) || state.is(BlockTags.PLANKS)) && state.isFaceSturdy(level, pos, Direction.UP)
                && pos.getY() < Depths.COLD_TOP - 1 && pos.getY() > Depths.MIN_Y + 6;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SNOW);
    }
}
