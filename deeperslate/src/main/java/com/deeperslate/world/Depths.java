package com.deeperslate.world;

import com.deeperslate.hazard.Blizzards;
import com.deeperslate.hazard.CaveIns;
import com.deeperslate.hazard.Hush;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Where the three layers lie: stone 62 to -42, deepslate -42 to -146, deeperslate from there to the bottom.
 * These numbers are the only place to change that: the build reads them for the world files (worldgen.gradle).
 * Lowering MIN_Y (by multiples of 16) is safe for existing worlds, see {@link OldChunks}.
 */
public final class Depths {
    public static final int MIN_Y = -512;
    public static final int DEEPSLATE_TOP = -42;
    public static final int COLD_TOP = -146;
    /** Never change this, or strongholds in existing worlds move. */
    public static final int LOWEST_STRONGHOLD = -256;

    private Depths() {}

    /** Moves one of Minecraft's own heights to the same place within the thicker layers. Matches worldgen.gradle. */
    public static int stretch(int y) {
        if (y >= 62) return y;
        return (int) Math.round(y >= 0 ? 62 - (62 - y) * 104 / 62.0 : -42 + y * 104 / 64.0);
    }

    /**
     * How deep in the cold a creature is: 0 above the frozen layer, 1 once well inside it.
     * Injury Adaptation calls this to cool the player's body.
     */
    public static float chill(Entity entity) {
        if (entity.getY() >= COLD_TOP || !isDeepWorld(entity.level())) return 0;
        return Mth.clamp((COLD_TOP - (float) entity.getY()) / 12.0F, 0.25F, 1.0F);
    }

    /** How hard a blizzard blows on a creature, 0 to 1. Injury Adaptation calls this from 0.8.0 on. */
    public static float storm(Entity entity) {
        return Blizzards.blowingOn(entity);
    }

    /** How frightening the surroundings are, 0 to 1: a cave-in or a blizzard. Injury Adaptation calls this from 0.8.0 on. */
    public static float dread(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return 0;
        return Math.max(CaveIns.isNear(level, entity.blockPosition()) ? 1 : 0, Math.max(Blizzards.strength(level) * chill(entity) * 0.5F, Hush.strength(level, entity.blockPosition()) * 0.8F));
    }

    // Superflat worlds also start at the lowest height, but have no layers.
    static boolean isDeepWorld(Level level) {
        if (level.dimension() != Level.OVERWORLD || level.getMinBuildHeight() != MIN_Y) return false;
        if (level instanceof ServerLevel server) return server.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator;
        return !com.deeperslate.client.ClientDepths.isFlat(level);
    }
}
