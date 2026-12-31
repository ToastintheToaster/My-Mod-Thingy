package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.client.sound.PlayerSounds;
import com.injuryadaptation.client.sound.SoundConfig;
import com.injuryadaptation.wounds.BrainEpisodes;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** What a brain damage episode looks like. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class BrainEffects {
    private static final int WHITE_TICKS = 28;
    private static final int PIXEL_TICKS = 90;
    /** Pixel sizes from the start of the episode to its end, for a window 1080 pixels high. */
    private static final int[] PIXELS = {28, 24, 20, 16, 12, 9, 6, 4, 3};
    private static final int SHAKE_FADE = 25;
    private static final RandomSource RANDOM = RandomSource.create();

    private static int flashAge = -1;
    private static int shakeAge = -1;
    private static float pitch;
    private static float yaw;
    private static float roll;
    private static float oldPitch;
    private static float oldYaw;
    private static float oldRoll;
    private static RenderTarget small;

    private BrainEffects() {}

    public static void start(BrainEpisodes.Kind kind) {
        if (kind == BrainEpisodes.Kind.FLASH) {
            flashAge = 0;
            PlayerSounds.brainFlash();
        } else if (kind == BrainEpisodes.Kind.SCRAMBLE) {
            HotbarStatic.scramble();
        } else {
            shakeAge = 0;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level == null) {
            flashAge = shakeAge = -1;
            return;
        }
        if (flashAge >= 0 && ++flashAge > PIXEL_TICKS) flashAge = -1;
        oldPitch = pitch;
        oldYaw = yaw;
        oldRoll = roll;
        float strength = 0;
        if (shakeAge >= 0) {
            shakeAge++;
            strength = shakeAge < BrainEpisodes.SHAKE_TICKS ? 0.15F + 0.85F * shakeAge / BrainEpisodes.SHAKE_TICKS
                    : 1 - (shakeAge - BrainEpisodes.SHAKE_TICKS) / (float) SHAKE_FADE;
            if (strength <= 0) {
                shakeAge = -1;
                strength = 0;
            }
        }
        pitch = jolt() * 3.5F * strength;
        yaw = jolt() * 3.5F * strength;
        roll = jolt() * 7 * strength;
    }

    private static float jolt() {
        return RANDOM.nextFloat() * 2 - 1;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (shakeAge < 0 && oldRoll == 0) return;
        float part = (float) event.getPartialTick();
        event.setPitch(event.getPitch() + Mth.lerp(part, oldPitch, pitch));
        event.setYaw(event.getYaw() + Mth.lerp(part, oldYaw, yaw));
        event.setRoll(event.getRoll() + Mth.lerp(part, oldRoll, roll));
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        if (flashAge < 0 || flashAge >= WHITE_TICKS || !SoundConfig.WHITE_FLASH.get()) return;
        float left = 1 - (flashAge + event.getPartialTick()) / WHITE_TICKS;
        int alpha = Mth.clamp((int) (255 * Math.min(1, left * 1.4F)), 0, 255);
        var graphics = event.getGuiGraphics();
        // In front of everything else on the HUD.
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 1000, alpha << 24 | 0xFFFFFF);
    }

    /** After the whole frame is drawn, menus included: shrinks the picture and blows it up again without smoothing. */
    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || flashAge < 0) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int step = Mth.clamp(flashAge * PIXELS.length / PIXEL_TICKS, 0, PIXELS.length - 1);
        int size = Math.max(2, Math.round(PIXELS[step] * main.height / 1080.0F));
        int width = Math.max(1, main.width / size);
        int height = Math.max(1, main.height / size);
        if (small == null) small = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        else if (small.width != width || small.height != height) small.resize(width, height, Minecraft.ON_OSX);
        copy(main, small);
        copy(small, main);
        main.bindWrite(true);
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }

    public static boolean isActive() {
        return flashAge >= 0 || shakeAge >= 0;
    }
}
