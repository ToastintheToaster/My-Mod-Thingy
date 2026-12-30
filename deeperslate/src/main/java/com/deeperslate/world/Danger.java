package com.deeperslate.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Which parts of the bottom layer are dangerous ground: patches a hundred blocks or so across, full of hazards. */
public final class Danger {
    private static final double WIDTH = 150;
    private static final double HEIGHT = 70;
    private static final double THRESHOLD = 0.42;

    private record Map(long seed, SimplexNoise noise) {}

    private static volatile Map map;

    private Danger() {}

    public static boolean isDangerous(long seed, BlockPos pos) {
        if (pos.getY() >= Depths.COLD_TOP) return false;
        Map now = map;
        if (now == null || now.seed != seed) map = now = new Map(seed, new SimplexNoise(new LegacyRandomSource(seed ^ 0x6A5DEE9L)));
        return now.noise.getValue(pos.getX() / WIDTH, pos.getY() / HEIGHT, pos.getZ() / WIDTH) > THRESHOLD;
    }
}
