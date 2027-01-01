package com.deeperslate.hazard;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import com.deeperslate.Network;
import com.deeperslate.monster.Reacher;
import com.deeperslate.world.Depths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Hush. Every sound in a part of the caves dies down, torches and fires go out one after another, and something listens.
 * Whoever keeps quiet gets through it. Running, digging and fighting fill up a measure, and when it is full a Reacher comes.
 */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Hush {
    /** The sounds fade and flames flicker. */
    public static final int RISING = 20 * 20;
    public static final int FADING = 20 * 5;
    public static final int RADIUS = 48;
    public static final float LOUD = 100;
    private static final int SHORTEST = 20 * 60;
    private static final int LONGEST = 20 * 100;
    private static final int REST = 20 * 60 * 10;
    private static final int MOST_REACHERS = 2;
    /** Rings of darkness grow this many blocks a tick. */
    private static final double SPREADS = 0.22;

    private static final class Quiet {
        final BlockPos centre;
        final int length;
        final Map<ServerPlayer, float[]> noise = new WeakHashMap<>();
        List<BlockPos> flames = List.of();
        int age;
        int called;

        Quiet(BlockPos centre, int length) {
            this.centre = centre;
            this.length = length;
        }
    }

    private static final Map<ServerLevel, Quiet> ACTIVE = new WeakHashMap<>();
    private static final Map<ServerLevel, Long> REST_UNTIL = new WeakHashMap<>();

    private Hush() {}

    /** How far it has taken hold, 0 to 1. The client uses the same curve. */
    public static float curve(int age, int length) {
        if (age < 0 || age >= length) return 0;
        return Mth.clamp(Math.min(age / (float) RISING, (length - age) / (float) FADING), 0, 1);
    }

    /** Whether it is completely silent there by now. */
    public static boolean isSilent(ServerLevel level, BlockPos pos) {
        Quiet quiet = ACTIVE.get(level);
        return quiet != null && quiet.age >= RISING && quiet.centre.closerThan(pos, RADIUS);
    }

    public static float strength(ServerLevel level, BlockPos pos) {
        Quiet quiet = ACTIVE.get(level);
        return quiet == null || !quiet.centre.closerThan(pos, RADIUS) ? 0 : curve(quiet.age, quiet.length);
    }

    public static float noiseOf(ServerPlayer player) {
        Quiet quiet = ACTIVE.get(player.serverLevel());
        float[] noise = quiet == null ? null : quiet.noise.get(player);
        return noise == null ? 0 : noise[0];
    }

    public static boolean start(ServerLevel level, BlockPos centre) {
        if (ACTIVE.containsKey(level)) return false;
        Quiet quiet = new Quiet(centre.immutable(), RISING + SHORTEST + level.random.nextInt(LONGEST - SHORTEST + 1));
        ACTIVE.put(level, quiet);
        sync(level, quiet);
        return true;
    }

    public static void stop(ServerLevel level) {
        Quiet quiet = ACTIVE.remove(level);
        if (quiet == null) return;
        REST_UNTIL.put(level, level.getGameTime() + REST);
        for (ServerPlayer player : level.players()) Network.hush(player, -1, 0, 0);
    }

    private static void sync(ServerLevel level, Quiet quiet) {
        for (ServerPlayer player : level.players()) {
            if (quiet.centre.closerThan(player.blockPosition(), RADIUS)) {
                float[] noise = quiet.noise.get(player);
                Network.hush(player, quiet.age, quiet.length, noise == null ? 0 : noise[0]);
            } else {
                Network.hush(player, -1, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getMinBuildHeight() != Depths.MIN_Y) return;
        if (level.getGameTime() % 4 == 0) SnuffedLights.of(level).restoreSome(level);
        Quiet quiet = ACTIVE.get(level);
        if (quiet == null) {
            if (level.getGameTime() % 20 == 0) maybeStart(level);
            return;
        }
        if (++quiet.age >= quiet.length) {
            stop(level);
            return;
        }
        if (quiet.age % 5 == 0) sync(level, quiet);
        if (quiet.age >= RISING / 2 && (quiet.age - RISING / 2) % 120 == 0) quiet.flames = flames(level, quiet.centre);
        darken(level, quiet);
        if (quiet.age < RISING) return;
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive() || !quiet.centre.closerThan(player.blockPosition(), RADIUS)) continue;
            add(quiet, player, 0);
            if (quiet.noise.get(player)[0] >= LOUD) answer(level, quiet, player);
            add(quiet, player, moving(player));
        }
    }

    private static float moving(ServerPlayer player) {
        if (!Noise.isMoving(player) || player.isCrouching()) return -0.5F;
        return Noise.isRunning(player) ? 0.9F : 0.22F;
    }

    private static void add(Quiet quiet, ServerPlayer player, float amount) {
        float[] noise = quiet.noise.computeIfAbsent(player, p -> new float[1]);
        noise[0] = Mth.clamp(noise[0] + amount, 0, LOUD);
    }

    /** It heard. */
    private static void answer(ServerLevel level, Quiet quiet, ServerPlayer player) {
        quiet.noise.get(player)[0] = LOUD * 0.35F;
        for (Reacher reacher : level.getEntitiesOfClass(Reacher.class, player.getBoundingBox().inflate(40))) {
            reacher.alert(player);
            return;
        }
        if (quiet.called >= MOST_REACHERS || level.getDifficulty() == Difficulty.PEACEFUL) return;
        for (int i = 0; i < 60; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double distance = 11 + level.random.nextDouble() * 9;
            BlockPos pos = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY() + level.random.nextInt(9) - 3, player.getZ() + Math.sin(angle) * distance);
            if (!level.isLoaded(pos) || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) continue;
            Reacher reacher = Deeperslate.REACHER.get().create(level);
            if (reacher == null) return;
            reacher.moveTo(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            if (!level.noCollision(reacher)) continue;
            level.addFreshEntity(reacher);
            reacher.alert(player);
            quiet.called++;
            return;
        }
    }

    /** Every burning thing that it can put out, nearest to the centre first. */
    private static List<BlockPos> flames(ServerLevel level, BlockPos centre) {
        List<BlockPos> found = new ArrayList<>();
        for (int x = (centre.getX() - RADIUS) >> 4; x <= (centre.getX() + RADIUS) >> 4; x++) {
            for (int z = (centre.getZ() - RADIUS) >> 4; z <= (centre.getZ() + RADIUS) >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (int i = 0; i < chunk.getSectionsCount(); i++) {
                    LevelChunkSection section = chunk.getSection(i);
                    int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (bottom > centre.getY() + RADIUS || bottom + 15 < centre.getY() - RADIUS || section.hasOnlyAir() || !section.maybeHas(SnuffedLights::goesOut)) continue;
                    for (int cell = 0; cell < 4096; cell++) {
                        if (!SnuffedLights.goesOut(section.getBlockState(cell & 15, cell >> 8, cell >> 4 & 15))) continue;
                        BlockPos pos = new BlockPos((x << 4) + (cell & 15), bottom + (cell >> 8), (z << 4) + (cell >> 4 & 15));
                        if (pos.closerThan(centre, RADIUS)) found.add(pos);
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(centre)));
        return found;
    }

    private static void darken(ServerLevel level, Quiet quiet) {
        if (quiet.flames.isEmpty()) return;
        if (quiet.age < RISING) {
            BlockPos flame = quiet.flames.get(level.random.nextInt(quiet.flames.size()));
            level.sendParticles(ParticleTypes.LARGE_SMOKE, flame.getX() + 0.5, flame.getY() + 0.7, flame.getZ() + 0.5, 1, 0.05, 0.05, 0.05, 0);
            return;
        }
        // From the edge inwards, so the dark closes in.
        double reach = RADIUS - (quiet.age - RISING) * SPREADS;
        List<BlockPos> left = new ArrayList<>(quiet.flames);
        int done = 0;
        while (!left.isEmpty() && done++ < 4) {
            BlockPos last = left.get(left.size() - 1);
            if (reach > 0 && last.distSqr(quiet.centre) < reach * reach) break;
            left.remove(left.size() - 1);
            SnuffedLights.of(level).snuff(level, last);
        }
        quiet.flames = left;
    }

    private static void maybeStart(ServerLevel level) {
        int minutes = Config.HUSH_MINUTES.get();
        if (minutes == 0 || level.getGameTime() < REST_UNTIL.getOrDefault(level, 0L) || Blizzards.strength(level) > 0) return;
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator() || Depths.chill(player) <= 0 || CaveIns.isNear(level, player.blockPosition())) continue;
            if (level.random.nextDouble() < 1.0 / (minutes * 60)) {
                start(level, player.blockPosition());
                return;
            }
        }
    }

    /** Everything that the game itself considers a noise. */
    @SubscribeEvent
    public static void onNoise(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getCause() instanceof ServerPlayer player)) return;
        Quiet quiet = ACTIVE.get(level);
        if (quiet == null || quiet.age < RISING || player.isCreative() || player.isSpectator() || !isSilent(level, player.blockPosition())) return;
        GameEvent noise = event.getVanillaEvent();
        float amount = noise == GameEvent.EXPLODE ? 100 : noise == GameEvent.PROJECTILE_SHOOT ? 30 : noise == GameEvent.BLOCK_DESTROY ? 20
                : noise == GameEvent.ENTITY_DAMAGE || noise == GameEvent.INSTRUMENT_PLAY ? 18 : noise == GameEvent.BLOCK_PLACE ? 9
                : noise == GameEvent.HIT_GROUND ? 7 : noise == GameEvent.CONTAINER_OPEN || noise == GameEvent.BLOCK_OPEN ? 8 : 0;
        if (amount > 0) add(quiet, player, amount);
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }
}
