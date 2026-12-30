package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.Util;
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

/** Flickering red static for burns and frostbite: over hurt limbs in the health menu, and around the edges of the view. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class WoundStatic {
    /** Noise textures from sparse to dense, each 64 by 64. */
    private static final ResourceLocation[] NOISE = new ResourceLocation[5];
    private static final int SIZE = 64;
    private static final int COLUMNS = 16;
    private static final int ROWS = 10;

    static {
        for (int i = 0; i < NOISE.length; i++) {
            NOISE[i] = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/gui/static_" + i + ".png");
        }
    }

    private WoundStatic() {}

    private static ResourceLocation noise(float severity) {
        return NOISE[Mth.clamp((int) (severity / 100 * NOISE.length), 0, NOISE.length - 1)];
    }

    /** A new random spot in the texture about 12 times a second. */
    private static int jump(int salt) {
        long frame = Util.getMillis() / 80;
        return (int) (Math.abs(Mth.murmurHash3Mixer((int) (frame * 31 + salt))) % SIZE);
    }

    static void drawOnLimb(GuiGraphics graphics, int x, int y, int width, int height, float severity, int salt) {
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.55F + 0.45F * severity / 100);
        graphics.blit(noise(severity), x, y, jump(salt), jump(salt + 7), width, height, SIZE, SIZE);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        PlayerHealthData health = Wounds.health(mc.player).orElse(null);
        if (health == null) return;
        float worst = 0;
        float total = 0;
        for (Limb limb : Limb.values()) {
            float severity = Wounds.severity(health, limb);
            worst = Math.max(worst, severity);
            total += severity;
        }
        float strength = Math.min(100, worst * 0.35F + total / Limb.values().length * 0.9F);
        if (strength < 4) return;
        drawOnScreen(event.getGuiGraphics(), strength);
    }

    private static void drawOnScreen(GuiGraphics graphics, float strength) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, noise(strength));
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float u = jump(1) / (float) SIZE;
        float v = jump(2) / (float) SIZE;
        for (int i = 0; i < COLUMNS; i++) {
            for (int j = 0; j < ROWS; j++) {
                vertex(buffer, pose, i, j + 1, width, height, u, v, strength);
                vertex(buffer, pose, i + 1, j + 1, width, height, u, v, strength);
                vertex(buffer, pose, i + 1, j, width, height, u, v, strength);
                vertex(buffer, pose, i, j, width, height, u, v, strength);
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /** Strong at the edges; the middle stays clear enough to play until the injuries are severe. */
    private static void vertex(BufferBuilder buffer, Matrix4f pose, int i, int j, int width, int height, float u, float v, float strength) {
        float x = i / (float) COLUMNS;
        float y = j / (float) ROWS;
        float edge = Mth.clamp(Mth.sqrt((x - 0.5F) * (x - 0.5F) * 3.2F + (y - 0.5F) * (y - 0.5F) * 3.2F), 0, 1);
        float alpha = strength / 100 * (0.12F + 0.75F * edge * edge);
        float px = x * width;
        float py = y * height;
        buffer.vertex(pose, px, py, 0).uv(px / SIZE + u, py / SIZE + v).color(1, 1, 1, alpha).endVertex();
    }
}
