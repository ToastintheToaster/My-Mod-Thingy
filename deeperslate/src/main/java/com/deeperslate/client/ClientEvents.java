package com.deeperslate.client;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.Gas;
import com.deeperslate.world.Depths;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Drifting snowflakes and pale fog in the frozen layer. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT)
public final class ClientEvents {
    static final float FOG_END = 56;
    private static final float GAS_FOG_END = 14;
    private static final float BLIZZARD_FOG_END = 13;
    private static final float HUSH_FOG_END = 17;
    private static float chill;
    private static float gas;

    private ClientEvents() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        Entity camera = mc.getCameraEntity();
        if (mc.level == null || camera == null) {
            chill = 0;
            gas = 0;
            DepthCulling.fogged = false;
            return;
        }
        gas = Mth.approach(gas, Gas.isBreathing(camera) ? 1 : 0, 0.12F);
        float target = Config.FROST_EFFECTS.get() ? Depths.chill(camera) : 0;
        chill = target == 0 && chill < 0.01F ? 0 : Mth.lerp(0.05F, chill, target);
        // Slightly before the fog opens up again, so terrain is back by the time it could be seen.
        boolean fogged = chill > 0.97F;
        if (fogged != DepthCulling.fogged) {
            DepthCulling.fogged = fogged;
            mc.levelRenderer.needsUpdate();
        }
        if (target == 0) return;
        RandomSource random = mc.level.random;
        for (int i = 0; i < 3; i++) {
            double x = camera.getX() + (random.nextDouble() - 0.5) * 16;
            double y = camera.getEyeY() + (random.nextDouble() - 0.3) * 8;
            double z = camera.getZ() + (random.nextDouble() - 0.5) * 16;
            if (mc.level.isEmptyBlock(BlockPos.containing(x, y, z))) {
                mc.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, (random.nextDouble() - 0.5) * 0.03, -0.02, (random.nextDouble() - 0.5) * 0.03);
            }
        }
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        tint(event, chill, 0.10F, 0.15F, 0.21F);
        tint(event, BlizzardEffects.whiteout(), 0.40F, 0.46F, 0.53F);
        tint(event, HushEffects.darkness(), 0.012F, 0.014F, 0.02F);
        tint(event, gas, 0.27F, 0.30F, 0.12F);
    }

    private static void tint(ViewportEvent.ComputeFogColor event, float amount, float red, float green, float blue) {
        if (amount <= 0) return;
        event.setRed(Mth.lerp(amount, event.getRed(), red));
        event.setGreen(Mth.lerp(amount, event.getGreen(), green));
        event.setBlue(Mth.lerp(amount, event.getBlue(), blue));
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        close(event, chill, 6, FOG_END);
        close(event, BlizzardEffects.whiteout(), 0, BLIZZARD_FOG_END);
        close(event, HushEffects.darkness(), 2, HUSH_FOG_END);
        close(event, gas, 0, GAS_FOG_END);
    }

    private static void close(ViewportEvent.RenderFog event, float amount, float near, float far) {
        if (amount <= 0 || event.getFarPlaneDistance() <= far) return;
        event.setNearPlaneDistance(Mth.lerp(amount, event.getNearPlaneDistance(), near));
        event.setFarPlaneDistance(Mth.lerp(amount, event.getFarPlaneDistance(), far));
        event.setCanceled(true);
    }
}
