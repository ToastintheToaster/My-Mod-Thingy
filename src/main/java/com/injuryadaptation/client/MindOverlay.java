package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** The edges of the view throbbing with fear, and the circle that shows how the brain and heart hold out while passed out. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class MindOverlay {
    private static final ResourceLocation VIGNETTE = new ResourceLocation("textures/misc/vignette.png");
    private static final float RADIUS = 54;
    private static final float SMALLEST = 26;
    /** How long the flat line stays after death, in milliseconds. */
    private static final long FLATLINE = 6000;
    private static long lastAlive;
    private static long flash;
    private static float shown;
    private static float radius = RADIUS;
    private static float redness;
    private static float down;

    private MindOverlay() {}

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerHealthData health = Wounds.health(mc.player).orElse(null);
        boolean alive = mc.player.isAlive();
        // The game drops this data soon after death.
        if (health == null && alive) return;
        GuiGraphics graphics = event.getGuiGraphics();
        float white = 1 - (Util.getMillis() - flash) / 600.0F;
        if (white > 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 600, (int) (white * 220) << 24 | 0xFFFFFF);
        float pulse = Heartbeat.pulse(event.getPartialTick());
        if (Heartbeat.fear() > 0.05F) edges(graphics, Heartbeat.fear() / 4, pulse);
        if (alive) lastAlive = Util.getMillis();
        // Dying while passed out leaves the flat line for a while.
        boolean out = alive ? PainBridge.isUnconscious(mc.player) : shown > 0 && Util.getMillis() - lastAlive < FLATLINE;
        shown = Mth.clamp(shown + (out ? 0.04F : -0.08F), 0, 1);
        if (shown > 0) {
            circle(graphics, health, alive);
        } else {
            HeartMonitor.clear();
            radius = RADIUS;
            redness = 0;
            down = 0;
        }
    }

    /** Whether the circle with the heart line is up. */
    static boolean isShown() {
        return shown > 0;
    }

    /** Shocked by a defibrillator. */
    static void flash() {
        flash = Util.getMillis();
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

    private static void circle(GuiGraphics graphics, @Nullable PlayerHealthData health, boolean alive) {
        float brain = alive ? Mth.clamp(health.getBrainHealth() / 100, 0, 1) : 0;
        boolean dying = !alive || health.getOxygen() <= 4 || health.getBrainHealth() < 30;
        redness = Mth.lerp(0.06F, redness, dying ? 1 : 0);
        // Closes in as the brain dies, but the heart line stays readable.
        radius = Mth.lerp(0.06F, radius, dying ? SMALLEST + (RADIUS - SMALLEST) * brain : RADIUS);
        int color = 0xFF0000 | (int) (255 - 200 * redness) << 8 | (int) (255 - 205 * redness);
        // Beats get weaker towards the end.
        float strength = Mth.clamp(0.25F + brain * 1.5F, 0, 1);
        // Makes room for the buttons of the death screen.
        int free = graphics.guiHeight() / 4 + 122 + (int) SMALLEST + 4 - graphics.guiHeight() / 2;
        down = Mth.lerp(0.08F, down, alive ? 0 : Math.max(0, free));
        HeartMonitor.draw(graphics, Math.round(down), radius, 5, brain, strength, color, shown);
    }
}
