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

/** Flickering static, red for burns and blue for frostbite: over hurt limbs in the health menu, and around the edges of the view. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class WoundStatic {
    /** Noise textures from sparse to dense, each 64 by 64. */
    enum Kind {
        BURN("static_"), FROST("frost_");

        private final ResourceLocation[] noise = new ResourceLocation[5];

        Kind(String name) {
            for (int i = 0; i < noise.length; i++) {
                noise[i] = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/gui/" + name + i + ".png");
            }
        }

        private ResourceLocation at(float severity) {
            return noise[Mth.clamp((int) (severity / 100 * noise.length), 0, noise.length - 1)];
        }
    }

    private static final int SIZE = 64;
    private static final int COLUMNS = 16;
    private static final int ROWS = 10;

    private WoundStatic() {}

    /** How long one picture stays, in milliseconds. The worse the injury, the more restless. */
    private static int pause(float severity) {
        return severity < 15 ? 260 : severity < 35 ? 170 : severity < 55 ? 110 : severity < 75 ? 70 : 38;
    }

    /** Another random spot in the texture after every pause. */
    private static int jump(int salt, float severity) {
        long frame = Util.getMillis() / pause(severity);
        return (int) (Math.abs(Mth.murmurHash3Mixer((int) (frame * 31 + salt))) % SIZE);
    }

    static void drawOnLimb(GuiGraphics graphics, Kind kind, int x, int y, int width, int height, float severity, int salt) {
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.55F + 0.45F * severity / 100);
        graphics.blit(kind.at(severity), x, y, jump(salt, severity), jump(salt + 7, severity), width, height, SIZE, SIZE);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    /** On a face it shows up in patches that keep jumping to other places. */
    static void drawOnFace(GuiGraphics graphics, Kind kind, int x, int y, int width, int height, float severity, int salt) {
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.65F + 0.35F * severity / 100);
        ResourceLocation noise = kind.at(Math.min(100, severity + 30));
        int patches = 2 + (int) (severity / 7);
        for (int i = 0; i < patches; i++) {
            int size = 4 + jump(salt + i * 5 + 1, severity) % 4 + (int) (severity / 20);
            int left = jump(salt + i * 5 + 2, severity) % Math.max(1, width - size + 1);
            int top = jump(salt + i * 5 + 3, severity) % Math.max(1, height - size + 1);
            graphics.blit(noise, x + left, y + top, jump(salt + i * 5 + 4, severity), jump(salt + i * 5 + 5, severity), size, size, SIZE, SIZE);
        }
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        PlayerHealthData health = Wounds.health(mc.player).orElse(null);
        if (health == null) return;
        for (Kind kind : Kind.values()) {
            float worst = 0;
            float total = 0;
            for (Limb limb : Limb.values()) {
                float severity = kind == Kind.BURN ? Wounds.burn(health, limb) : Wounds.frostbite(health, limb);
                worst = Math.max(worst, severity);
                total += severity;
            }
            float strength = Math.min(100, worst * 0.35F + total / Limb.values().length * 0.9F);
            if (strength >= 4) drawOnScreen(event.getGuiGraphics(), kind, strength);
        }
    }

    private static void drawOnScreen(GuiGraphics graphics, Kind kind, float strength) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, kind.at(strength));
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f pose = graphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float u = jump(1 + kind.ordinal() * 50, strength) / (float) SIZE;
        float v = jump(2 + kind.ordinal() * 50, strength) / (float) SIZE;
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
