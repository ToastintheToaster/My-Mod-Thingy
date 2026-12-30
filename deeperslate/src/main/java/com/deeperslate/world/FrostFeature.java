package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Snow drifts on cave floors and ice hanging from the ceiling, wherever a cave is found in the frozen layer. */
public class FrostFeature extends Feature<NoneFeatureConfiguration> {
    private static final int REACH = 12;

    public FrostFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        if (!level.isEmptyBlock(origin)) return false;
        int radius = 2 + random.nextInt(3);
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                double edge = 1 - Math.sqrt(x * x + z * z) / (radius + 0.5);
                if (edge <= 0 || random.nextFloat() < 0.15F) continue;
                BlockPos column = origin.offset(x, 0, z);
                snow(level, random, column, edge);
                if (random.nextFloat() < 0.18F) icicle(level, random, column, edge);
            }
        }
        return true;
    }

    private static void snow(WorldGenLevel level, RandomSource random, BlockPos from, double edge) {
        BlockPos floor = surface(level, from, Direction.DOWN);
        if (floor == null || floor.getY() + 1 >= Depths.COLD_TOP) return;
        int layers = 1 + (int) (edge * 4 * random.nextFloat());
        BlockState state = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
        if (state.canSurvive(level, floor.above())) level.setBlock(floor.above(), state, 2);
    }

    private static void icicle(WorldGenLevel level, RandomSource random, BlockPos from, double edge) {
        BlockPos ceiling = surface(level, from, Direction.UP);
        if (ceiling == null || ceiling.getY() >= Depths.COLD_TOP) return;
        int length = 1 + random.nextInt(1 + (int) (edge * 4));
        for (int i = 1; i <= length; i++) {
            BlockPos pos = ceiling.below(i);
            // Leaves room to walk underneath.
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.below(3))) return;
            level.setBlock(pos, (i == 1 && length > 2 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState(), 2);
        }
    }

    /** The first solid stone found in that direction, or null when it's too far, or something else is in the way. */
    static BlockPos surface(WorldGenLevel level, BlockPos from, Direction direction) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < REACH; i++) {
            if (level.isOutsideBuildHeight(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) return state.isFaceSturdy(level, pos, direction.getOpposite()) && !state.is(BlockTags.ICE)
                    && !state.is(Deeperslate.THIN_ICE.get()) ? pos.immutable() : null;
            pos.move(direction);
        }
        return null;
    }
}
