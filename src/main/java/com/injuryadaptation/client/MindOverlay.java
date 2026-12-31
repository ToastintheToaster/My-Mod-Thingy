package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** The edges of the view throbbing with fear, and the circle that shows how the brain and heart hold out while passed out. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class MindOverlay {
    private static final ResourceLocation VIGNETTE = new ResourceLocation("textures/misc/vignette.png");
    private static final int STEPS = 96;
    private static final float RADIUS = 38;
    private static float shown;
    private static float radius = RADIUS;
    private static float redness;

    private MindOverlay() {}

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerHealthData health = Wounds.health(mc.player).orElse(null);
        if (health == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        float pulse = Heartbeat.pulse(event.getPartialTick());
        if (Heartbeat.fear() > 0.05F) edges(graphics, Heartbeat.fear() / 4, pulse);
        boolean out = mc.player.isAlive() && PainBridge.isUnconscious(mc.player);
        shown = Mth.clamp(shown + (out ? 0.04F : -0.08F), 0, 1);
        if (shown > 0) circle(graphics, health, pulse);
    }

    private static void edges(GuiGraphics graphics, float fear, float pulse) {
        float strength = fear * (0.45F + 0.55F * pulse);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        // What is taken away: a little less red, so the edges turn a deep red.
        graphics.setColor(strength * 0.62F, strength, strength, 1);
        graphics.blit(VIGNETTE, 0, 0, -90, 0, 0, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight());
        // And a soft red glow, which also shows in the dark.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        graphics.setColor(fear * (0.07F + 0.3F * pulse), 0, 0.01F * fear, 1);
        graphics.blit(VIGNETTE, 0, 0, -90, 0, 0, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight());
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void circle(GuiGraphics graphics, PlayerHealthData health, float pulse) {
        float brain = Mth.clamp(health.getBrainHealth() / 100, 0, 1);
        boolean dying = health.getOxygen() <= 4 || health.getBrainHealth() < 30;
        redness = Mth.lerp(0.06F, redness, dying ? 1 : 0);
        // Closes in as the brain dies.
        radius = Mth.lerp(0.06F, radius, dying ? 5 + (RADIUS - 5) * brain : RADIUS);
        float x = graphics.guiWidth() / 2.0F;
        float y = graphics.guiHeight() / 2.0F;
        int color = 0xFF0000 | (int) (255 - 200 * redness) << 8 | (int) (255 - 205 * redness);
        float r = radius + pulse * 2.5F;
        float thick = 2 + pulse * 1.6F;
        graphics.flush();
        // All of the ring faintly, and the part of the brain that is left on top of it.
        ring(graphics, x, y, r, 1.2F, 1, color, 0.22F * shown);
        ring(graphics, x, y, r, thick, brain, color, (0.7F + 0.3F * pulse) * shown);
        // Each beat sends out a faint ripple.
        if (pulse > 0.02F) ring(graphics, x, y, r + (1 - pulse) * 14, 1, 1, color, pulse * 0.35F * shown);
    }

    /** Clockwise from the top. */
    private static void ring(GuiGraphics graphics, float x, float y, float r, float thick, float part, int color, float alpha) {
        if (part <= 0 || alpha <= 0.004F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f pose = graphics.pose().last().pose();
        var buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        int steps = Math.max(1, Mth.ceil(STEPS * part));
        int a = (int) (Mth.clamp(alpha, 0, 1) * 255);
        for (int i = 0; i <= steps; i++) {
            double angle = Math.PI * 2 * part * i / steps;
            float sin = (float) Math.sin(angle);
            float cos = (float) -Math.cos(angle);
            for (float edge : new float[] {r - thick / 2, r + thick / 2}) {
                buffer.vertex(pose, x + sin * edge, y + cos * edge, 500).color(color >> 16 & 255, color >> 8 & 255, color & 255, a).endVertex();
            }
        }
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }
}
