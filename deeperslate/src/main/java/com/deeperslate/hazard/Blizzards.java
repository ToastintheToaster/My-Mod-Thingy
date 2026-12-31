package com.deeperslate.hazard;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import com.deeperslate.Network;
import com.deeperslate.world.Depths;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Storms through the frozen layer: a minute of rising wind, then snow, fog and deadly cold for three minutes at most. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Blizzards {
    public static final int RISING = 20 * 60;
    public static final int FADING = 20 * 8;
    private static final int SHORTEST = 20 * 60;
    private static final int LONGEST = 20 * 180;
    private static final int REST = 20 * 60 * 10;
    /** How strong the wind is just before the snow arrives. */
    private static final float BREEZE = 0.35F;
    private static final int SHELTER_REACH = 9;
    private static final int DEEPEST_SNOW = 4;

    private static final class Storm {
        int age = -1;
        /** From the first breeze until the wind dies down. */
        int length;
        long restUntil;
    }

    private static final Map<ServerLevel, Storm> STORMS = new WeakHashMap<>();
    private static final Map<Entity, float[]> EXPOSURE = new WeakHashMap<>();

    private Blizzards() {}

    /** Strength of a storm this many ticks after the first breeze. The client uses the same curve. */
    public static float curve(int age, int length) {
        if (age < 0 || age >= length) return 0;
        if (age < RISING) return BREEZE * Mth.square(age / (float) RISING);
        float grown = Math.min(1, BREEZE + (age - RISING) / 100.0F);
        return Math.min(grown, (length - age) / (float) FADING);
    }

    public static float strength(ServerLevel level) {
        Storm storm = STORMS.get(level);
        return storm == null ? 0 : curve(storm.age, storm.length);
    }

    /** Wind and cold that actually reach someone: walls around them keep most of it out. */
    public static float blowingOn(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return 0;
        float strength = strength(level) * Depths.chill(entity);
        if (strength <= 0) return 0;
        float[] known = EXPOSURE.computeIfAbsent(entity, e -> new float[] {-1000, 0});
        if (Math.abs(entity.tickCount - known[0]) >= 20) {
            known[0] = entity.tickCount;
            known[1] = exposure(entity);
        }
        return strength * known[1];
    }

    /** 0.1 in a small closed room, 1 in an open cave. */
    public static float exposure(Entity entity) {
        Vec3 eyes = entity.getEyePosition();
        int open = 0;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 4;
            Vec3 way = i < 8 ? new Vec3(Math.cos(angle), 0, Math.sin(angle)) : new Vec3(Math.cos(angle + 0.4) * 0.7, 0.7, Math.sin(angle * 2 + 0.4) * 0.7);
            HitResult hit = entity.level().clip(new ClipContext(eyes, eyes.add(way.scale(SHELTER_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() == HitResult.Type.MISS) open++;
        }
        return Mth.clamp(open / 4.0F, 0.1F, 1);
    }

    /** Starts one now. False when one is already going. */
    public static boolean start(ServerLevel level) {
        Storm storm = STORMS.computeIfAbsent(level, l -> new Storm());
        if (storm.age >= 0) return false;
        RandomSource random = level.random;
        // Two rolls, lower one wins: long storms are rare.
        int snow = SHORTEST + Math.min(random.nextInt(LONGEST - SHORTEST + 1), random.nextInt(LONGEST - SHORTEST + 1));
        storm.age = 0;
        storm.length = RISING + snow;
        sync(level, storm);
        return true;
    }

    private static void sync(ServerLevel level, Storm storm) {
        for (ServerPlayer player : level.players()) Network.blizzard(player, storm.age, storm.length);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getMinBuildHeight() != Depths.MIN_Y) return;
        Storm storm = STORMS.computeIfAbsent(level, l -> new Storm());
        if (storm.age < 0) {
            if (level.getGameTime() % 20 == 0 && level.getGameTime() >= storm.restUntil) maybeStart(level);
            return;
        }
        if (++storm.age >= storm.length) {
            storm.age = -1;
            storm.restUntil = level.getGameTime() + REST;
            sync(level, storm);
            return;
        }
        // Now and then again, for those who just arrived.
        if (storm.age % 60 == 0) sync(level, storm);
        float strength = curve(storm.age, storm.length);
        if (strength <= BREEZE) return;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || Depths.chill(player) <= 0) continue;
            if (storm.age % 3 == 0) settle(level, spot(player, level.random, 10));
            if (storm.age % 4 == 0) CaveIns.shakeLoose(level, spot(player, level.random, 12), false);
            if (!ModList.get().isLoaded("injury_adaptation") && player.canFreeze() && !player.isCreative()) {
                player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 40, player.getTicksFrozen() + Math.round(4 * blowingOn(player))));
            }
        }
    }

    private static void maybeStart(ServerLevel level) {
        int minutes = Config.BLIZZARD_MINUTES.get();
        if (minutes == 0) return;
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator() || Depths.chill(player) <= 0) continue;
            if (level.random.nextDouble() < 1.0 / (minutes * 60)) {
                start(level);
                return;
            }
        }
    }

    private static BlockPos spot(ServerPlayer player, RandomSource random, int reach) {
        return player.blockPosition().offset(random.nextInt(reach * 2 + 1) - reach, 1 + random.nextInt(4), random.nextInt(reach * 2 + 1) - reach);
    }

    /** Drifts of snow, but never over thin ice, which has to stay visible. */
    private static void settle(ServerLevel level, BlockPos from) {
        if (!level.isLoaded(from) || !level.isEmptyBlock(from)) return;
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < 10 && level.isEmptyBlock(pos); i++) pos.move(Direction.DOWN);
        BlockState ground = level.getBlockState(pos);
        if (ground.is(Blocks.SNOW)) {
            int layers = ground.getValue(SnowLayerBlock.LAYERS);
            if (layers < DEEPEST_SNOW) level.setBlockAndUpdate(pos, ground.setValue(SnowLayerBlock.LAYERS, layers + 1));
            return;
        }
        BlockPos above = pos.above();
        BlockState snow = Blocks.SNOW.defaultBlockState();
        if (!ground.isAir() && !ground.is(Deeperslate.THIN_ICE.get()) && level.getBlockState(above).is(Blocks.AIR) | level.getBlockState(above).is(Blocks.CAVE_AIR)
                && snow.canSurvive(level, above)) {
            level.setBlockAndUpdate(above, snow);
        }
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) STORMS.remove(level);
    }
}
