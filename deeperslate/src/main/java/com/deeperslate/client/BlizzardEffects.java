package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.Blizzards;
import com.deeperslate.world.Depths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Wind, driving snow and white-out. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT)
public final class BlizzardEffects {
    private static final int FLAKES = 45;
    private static int age = -1;
    private static int length;
    /** Smoothed: the storm where the player is, and how much of it gets in. */
    private static float storm;
    private static float exposure = 1;
    private static Wind wind;

    private BlizzardEffects() {}

    public static void update(int newAge, int newLength) {
        age = newAge;
        length = newLength;
    }

    /** How much the view is taken over by snow. The rising wind doesn't bring any yet. */
    static float whiteout() {
        return Mth.clamp((storm - 0.3F) / 0.7F, 0, 1) * (0.35F + 0.65F * exposure);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        Entity camera = mc.getCameraEntity();
        if (mc.level == null || camera == null) {
            age = -1;
            storm = 0;
            return;
        }
        if (age >= 0) age++;
        float target = age < 0 ? 0 : Blizzards.curve(age, length) * Depths.chill(camera);
        storm = target < 0.002F && storm < 0.002F ? 0 : Mth.lerp(0.05F, storm, target);
        if (storm <= 0) return;
        if (camera.tickCount % 10 == 0) exposure = Mth.lerp(0.4F, exposure, Blizzards.exposure(camera));
        if (wind == null || wind.isStopped() || !mc.getSoundManager().isActive(wind) && camera.tickCount % 40 == 0) {
            wind = new Wind();
            mc.getSoundManager().play(wind);
        }
        RandomSource random = mc.level.random;
        // The wind turns slowly.
        double way = mc.level.getGameTime() / 900.0;
        double speed = 0.15 + storm * 0.75;
        double x = Math.cos(way) * speed;
        double z = Math.sin(way) * speed;
        float amount = whiteout() * FLAKES + storm * 3;
        int flakes = (int) amount + (random.nextFloat() < amount - (int) amount ? 1 : 0);
        for (int i = 0; i < flakes; i++) {
            double px = camera.getX() - x * 6 + (random.nextDouble() - 0.5) * 18;
            double py = camera.getEyeY() + (random.nextDouble() - 0.35) * 9;
            double pz = camera.getZ() - z * 6 + (random.nextDouble() - 0.5) * 18;
            if (mc.level.isEmptyBlock(BlockPos.containing(px, py, pz))) {
                mc.level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz, x, -0.05 - random.nextDouble() * 0.08, z);
            }
        }
    }

    /** Minecraft's rushing-air loop, heard from everywhere. */
    private static final class Wind extends AbstractTickableSoundInstance {
        Wind() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (storm <= 0) {
                stop();
                return;
            }
            float gust = 0.85F + 0.15F * Mth.sin((float) (System.currentTimeMillis() % 100000) / 900.0F);
            volume = Mth.clamp(storm * 1.4F, 0, 1) * (0.3F + 0.7F * exposure) * gust;
            pitch = 0.55F + 0.35F * storm * gust;
        }
    }
}
