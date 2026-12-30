package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.SpikeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small groups of stalactites, with some stalagmites below them. */
public class SpikeFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SPREAD = 4;

    public SpikeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (!level.isEmptyBlock(context.origin())) return false;
        int count = 4 + random.nextInt(8);
        for (int i = 0; i < count; i++) {
            BlockPos at = context.origin().offset(random.nextInt(SPREAD * 2 + 1) - SPREAD, 0, random.nextInt(SPREAD * 2 + 1) - SPREAD);
            BlockPos roof = FrostFeature.surface(level, at, Direction.UP);
            BlockPos floor = FrostFeature.surface(level, at, Direction.DOWN);
            int room = roof == null || floor == null ? 8 : roof.getY() - floor.getY() - 1;
            if (room < 4) continue;
            if (roof != null) grow(level, roof, Direction.DOWN, 1 + random.nextInt(Math.min(5, room / 2)));
            if (floor != null && random.nextFloat() < 0.6F) grow(level, floor, Direction.UP, 1 + random.nextInt(Math.min(4, room / 2)));
        }
        return true;
    }

    private static void grow(WorldGenLevel level, BlockPos from, Direction points, int length) {
        if (from.getY() >= Depths.COLD_TOP || !level.getBlockState(from).is(Deeperslate.DEEPERSLATE.get())) return;
        for (int i = 1; i <= length; i++) {
            BlockPos pos = from.relative(points, i);
            BlockState there = level.getBlockState(pos);
            if (!there.isAir() && !there.is(Blocks.SNOW)) length = i - 1;
        }
        for (int i = 1; i <= length; i++) {
            DripstoneThickness thickness = i == length ? DripstoneThickness.TIP : i == length - 1 ? DripstoneThickness.FRUSTUM
                    : i == 1 ? DripstoneThickness.BASE : DripstoneThickness.MIDDLE;
            level.setBlock(from.relative(points, i), Deeperslate.SPIKE.get().defaultBlockState()
                    .setValue(SpikeBlock.POINTS, points).setValue(SpikeBlock.THICKNESS, thickness), 2);
        }
    }
}
