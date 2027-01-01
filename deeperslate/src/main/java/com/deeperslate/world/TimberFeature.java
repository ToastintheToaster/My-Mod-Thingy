package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jetbrains.annotations.Nullable;

/** Someone propped up the narrow tunnels long ago. What is left of it is the only wood down there. */
public class TimberFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation LOOT = new ResourceLocation("chests/abandoned_mineshaft");
    private static final int REACH = 13;
    private static final int EVERY = 4;
    private static final int WIDEST = 6;
    private static final int LEAST_FRAMES = 3;

    /** One frame: the floor in the middle, and how far it is to the walls. */
    private record Frame(BlockPos middle, int left, int right, int height) {}

    public TimberFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos start = floorNear(level, context.origin());
        if (start == null) return false;
        for (Direction way : random.nextBoolean() ? new Direction[] {Direction.NORTH, Direction.EAST} : new Direction[] {Direction.EAST, Direction.NORTH}) {
            Frame first = frame(level, start, way);
            if (first == null) continue;
            List<Frame> frames = new ArrayList<>();
            frames.add(first);
            follow(level, start, way, frames);
            follow(level, start, way.getOpposite(), frames);
            if (frames.size() < LEAST_FRAMES) continue;
            for (Frame frame : frames) build(level, random, frame, way);
            if (random.nextInt(4) == 0) barrel(level, random, frames.get(frames.size() - 1), way);
            return true;
        }
        return false;
    }

    private static boolean open(WorldGenLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() && !state.is(Deeperslate.GAS.get()) || state.is(Blocks.SNOW);
    }

    private static boolean rock(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) && level.getFluidState(pos).isEmpty();
    }

    /** The first open block above a cave floor. */
    @Nullable
    private static BlockPos floorNear(WorldGenLevel level, BlockPos from) {
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < 14 && !open(level, pos); i++) pos.move(Direction.UP);
        for (int i = 0; i < 14 && open(level, pos); i++) pos.move(Direction.DOWN);
        return rock(level, pos) && open(level, pos.above()) ? pos.above().immutable() : null;
    }

    /** Null where it is too wide, too high, too low or not a tunnel at all. */
    @Nullable
    private static Frame frame(WorldGenLevel level, BlockPos floor, Direction way) {
        int high = 1;
        while (high < 7 && open(level, floor.above(high))) high++;
        if (high < 3 || high > 6) return null;
        Direction side = way.getClockWise();
        int left = free(level, floor.above(), side.getOpposite());
        int right = free(level, floor.above(), side);
        int wide = left + right + 1;
        return wide < 2 || wide > WIDEST ? null : new Frame(floor, left, right, Math.min(4, high));
    }

    private static int free(WorldGenLevel level, BlockPos from, Direction side) {
        int free = 0;
        while (free < WIDEST && open(level, from.relative(side, free + 1))) free++;
        return free;
    }

    /** Walks along the tunnel, up and down with its floor, and keeps to the middle. */
    private static void follow(WorldGenLevel level, BlockPos start, Direction way, List<Frame> frames) {
        BlockPos at = start;
        Direction side = way.getClockWise();
        for (int i = 1; i <= REACH; i++) {
            at = at.relative(way);
            if (!open(level, at)) at = at.above();
            for (int k = 0; k < 2 && open(level, at.below()); k++) at = at.below();
            if (!open(level, at) || !open(level, at.above()) || !rock(level, at.below())) return;
            int right = free(level, at.above(), side);
            int left = free(level, at.above(), side.getOpposite());
            BlockPos middle = right - left > 1 ? at.relative(side) : left - right > 1 ? at.relative(side.getOpposite()) : at;
            if (open(level, middle) && rock(level, middle.below()) && middle.closerThan(start, REACH + 1)) at = middle;
            if (i % EVERY != 0) continue;
            Frame frame = frame(level, at, way);
            if (frame == null) return;
            frames.add(frame);
        }
    }

    private static void build(WorldGenLevel level, RandomSource random, Frame frame, Direction way) {
        Direction side = way.getClockWise();
        BlockState log = Deeperslate.ANCIENT_LOG.get().defaultBlockState();
        int top = frame.height - 1;
        boolean collapsed = random.nextInt(6) == 0;
        for (int across : new int[] {-frame.left, frame.right}) {
            BlockPos foot = frame.middle.relative(side, across);
            for (int k = 0; k < 2 && open(level, foot.below()); k++) foot = foot.below();
            int until = frame.middle.getY() + (collapsed && random.nextBoolean() ? random.nextInt(2) : top);
            for (BlockPos pos = foot; pos.getY() < until; pos = pos.above()) if (open(level, pos)) put(level, pos, log);
        }
        for (int across = -frame.left; across <= frame.right; across++) {
            BlockPos pos = frame.middle.above(top).relative(side, across);
            boolean gone = collapsed && random.nextInt(3) > 0 || random.nextInt(14) == 0;
            if (!gone && open(level, pos)) put(level, pos, log.setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            BlockPos below = pos.below();
            if (gone || across == -frame.left || across == frame.right || !open(level, below)) continue;
            if (random.nextInt(22) == 0) level.setBlock(below, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
            else if (random.nextInt(16) == 0) level.setBlock(below, Blocks.COBWEB.defaultBlockState(), 2);
        }
        // Boards from the roof, some still up there, some on the ground
        for (int along = 1; along < EVERY; along++) {
            for (int across = -frame.left; across <= frame.right; across++) {
                BlockPos roof = frame.middle.above(top).relative(side, across).relative(way, along);
                if (random.nextInt(4) == 0 && open(level, roof) && rock(level, roof.above())) put(level, roof, Deeperslate.ANCIENT_PLANKS.get().defaultBlockState());
                BlockPos ground = frame.middle.relative(side, across).relative(way, along);
                if (random.nextInt(collapsed ? 7 : 26) == 0 && open(level, ground) && rock(level, ground.below())) {
                    put(level, ground, random.nextBoolean() ? Deeperslate.ANCIENT_PLANKS.get().defaultBlockState()
                            : log.setValue(RotatedPillarBlock.AXIS, random.nextBoolean() ? way.getAxis() : side.getAxis()));
                }
            }
        }
    }

    private static void barrel(WorldGenLevel level, RandomSource random, Frame frame, Direction way) {
        BlockPos pos = frame.middle.relative(way.getClockWise(), frame.right > 0 ? frame.right - 1 : 0);
        if (!open(level, pos) || !rock(level, pos.below())) return;
        level.setBlock(pos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), 2);
        RandomizableContainerBlockEntity.setLootTable(level, random, pos, LOOT);
    }

    private static void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 2);
    }
}
