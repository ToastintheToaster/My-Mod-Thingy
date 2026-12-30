package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Winding veins of suspicious deeperslate, a few blocks thick and up to about forty long. */
public class VeinFeature extends Feature<NoneFeatureConfiguration> {
    /** Features may not write further than this from where they start. */
    private static final int REACH = 14;

    public VeinFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        BlockState vein = Deeperslate.SUSPICIOUS.get().defaultBlockState();
        double x = 0;
        double y = 0;
        double z = 0;
        double heading = random.nextDouble() * Math.PI * 2;
        double slope = 0;
        int placed = 0;
        int steps = 22 + random.nextInt(24);
        for (int i = 0; i < steps; i++) {
            heading += (random.nextDouble() - 0.5) * 0.9;
            slope = Mth.clamp(slope + (random.nextDouble() - 0.5) * 0.5, -0.7, 0.7);
            // Turns back before it would leave the area.
            if (x * x + z * z > (REACH - 4) * (REACH - 4)) heading = Math.atan2(-z, -x) + (random.nextDouble() - 0.5);
            x += Math.cos(heading);
            z += Math.sin(heading);
            y += slope;
            double thick = 1.1 + random.nextDouble() * 1.1;
            int size = Mth.ceil(thick);
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(Mth.floor(x) - size, Mth.floor(y) - size, Mth.floor(z) - size),
                    origin.offset(Mth.floor(x) + size, Mth.floor(y) + size, Mth.floor(z) + size))) {
                double dx = pos.getX() - origin.getX() - x;
                double dy = pos.getY() - origin.getY() - y;
                double dz = pos.getZ() - origin.getZ() - z;
                if (dx * dx + dy * dy + dz * dz > thick * thick || !level.getBlockState(pos).is(Deeperslate.DEEPERSLATE.get())) continue;
                level.setBlock(pos, vein, 2);
                placed++;
            }
        }
        return placed > 0;
    }
}
