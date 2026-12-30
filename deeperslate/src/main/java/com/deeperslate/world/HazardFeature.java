package com.deeperslate.world;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Gas and thin ice: common on dangerous ground, rare elsewhere. */
public class HazardFeature extends Feature<NoneFeatureConfiguration> {
    private static final TagKey<Block> CAVE_ROCK = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "cave_rock"));
    private static final float ELSEWHERE = 0.04F;
    private static final int GAS_REACH = 6;
    private static final int MOST_GAS = 130;
    private static final int LEAST_ICE = 12;

    public HazardFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        double amount = Config.HAZARDS.get();
        if (random.nextDouble() >= amount) return false;
        if (!Danger.isDangerous(level.getSeed(), origin) && random.nextFloat() >= ELSEWHERE) return false;
        float kind = random.nextFloat();
        if (kind < 0.2F) return pocket(level, random, origin);
        BlockPos floor = floorNear(level, origin);
        if (floor == null) return false;
        return kind < 0.38F ? pool(level, random, floor.above()) : pit(level, random, floor);
    }

    /** The cave floor closest below, or below the first opening above. */
    private static BlockPos floorNear(WorldGenLevel level, BlockPos from) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < 16 && !level.isEmptyBlock(pos); i++) pos.move(Direction.UP);
        if (!level.isEmptyBlock(pos)) return null;
        for (int i = 0; i < 24; i++) {
            BlockState state = level.getBlockState(pos);
            if (!open(state)) return state.is(CAVE_ROCK) && pos.getY() < Depths.COLD_TOP - 1 && pos.getY() > Depths.MIN_Y + 14 ? pos.immutable() : null;
            pos.move(Direction.DOWN);
        }
        return null;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SNOW);
    }

    /** A bubble of gas closed off in the rock. */
    private static boolean pocket(WorldGenLevel level, RandomSource random, BlockPos centre) {
        double wide = 1.8 + random.nextDouble() * 1.8;
        double high = 1.4 + random.nextDouble() * 1.2;
        if (centre.getY() - high < Depths.MIN_Y + 8) return false;
        int placed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-4, -3, -4), centre.offset(4, 3, 4))) {
            double x = (pos.getX() - centre.getX()) / wide;
            double y = (pos.getY() - centre.getY()) / high;
            double z = (pos.getZ() - centre.getZ()) / wide;
            if (x * x + y * y + z * z > 1 || !level.getBlockState(pos).is(CAVE_ROCK)) continue;
            level.setBlock(pos, Deeperslate.GAS.get().defaultBlockState(), 2);
            placed++;
        }
        return placed > 0;
    }

    /** Gas that has collected in the low part of a cave, a little over head height. */
    private static boolean pool(WorldGenLevel level, RandomSource random, BlockPos start) {
        int top = start.getY() + 1 + random.nextInt(3);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(start);
        seen.add(start);
        int placed = 0;
        while (!next.isEmpty() && placed < MOST_GAS) {
            BlockPos pos = next.poll();
            if (!level.isEmptyBlock(pos)) continue;
            level.setBlock(pos, Deeperslate.GAS.get().defaultBlockState(), 2);
            placed++;
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                int x = beside.getX() - start.getX();
                int z = beside.getZ() - start.getZ();
                if (beside.getY() <= top && beside.getY() >= start.getY() - 3 && x * x + z * z <= GAS_REACH * GAS_REACH && seen.add(beside)) next.add(beside);
            }
        }
        return placed > 0;
    }

    /** A pit with stalagmites at the bottom and a sheet of thin ice level with the floor around it. */
    private static boolean pit(WorldGenLevel level, RandomSource random, BlockPos centre) {
        double radius = 2.6 + random.nextDouble() * 2.2;
        List<BlockPos> sheet = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(centre);
        seen.add(centre);
        while (!next.isEmpty()) {
            BlockPos pos = next.poll();
            if (!level.getBlockState(pos).is(CAVE_ROCK) || !open(level.getBlockState(pos.above()))) continue;
            sheet.add(pos);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos beside = pos.relative(side);
                int x = beside.getX() - centre.getX();
                int z = beside.getZ() - centre.getZ();
                if (x * x + z * z <= radius * radius + random.nextInt(3) && seen.add(beside)) next.add(beside);
            }
        }
        if (sheet.size() < LEAST_ICE) return false;
        int depth = 5 + random.nextInt(4);
        for (BlockPos top : sheet) {
            double edge = Math.sqrt(top.distSqr(centre)) / radius;
            int down = Math.max(3, depth - (int) (edge * edge * 2));
            BlockPos bottom = null;
            for (int i = 1; i <= down; i++) {
                BlockState state = level.getBlockState(top.below(i));
                if (open(state)) continue;
                if (!state.is(CAVE_ROCK)) break;
                level.setBlock(top.below(i), Blocks.CAVE_AIR.defaultBlockState(), 2);
                bottom = top.below(i + 1);
            }
            level.setBlock(top.above(), Blocks.CAVE_AIR.defaultBlockState(), 2);
            level.setBlock(top, Deeperslate.THIN_ICE.get().defaultBlockState(), 2);
            if (bottom != null && random.nextFloat() < 0.4F) SpikeFeature.grow(level, bottom, Direction.UP, 1 + random.nextInt(2));
        }
        return true;
    }
}
