package com.deeperslate.client;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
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
    private static float chill;

    private ClientEvents() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        Entity camera = mc.getCameraEntity();
        if (mc.level == null || camera == null) {
            chill = 0;
            DepthCulling.fogged = false;
            return;
        }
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
        if (chill <= 0 || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        event.setRed(Mth.lerp(chill, event.getRed(), 0.10F));
        event.setGreen(Mth.lerp(chill, event.getGreen(), 0.15F));
        event.setBlue(Mth.lerp(chill, event.getBlue(), 0.21F));
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (chill <= 0 || event.getCamera().getFluidInCamera() != FogType.NONE || event.getFarPlaneDistance() <= FOG_END) return;
        event.setNearPlaneDistance(Mth.lerp(chill, event.getNearPlaneDistance(), 6));
        event.setFarPlaneDistance(Mth.lerp(chill, event.getFarPlaneDistance(), FOG_END));
        event.setCanceled(true);
    }
}
