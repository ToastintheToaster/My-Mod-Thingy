package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** How status icons move, and the banner above critical ones. */
public final class MoodleMotion {
    private static final int RIBBON = 30;
    /** Half its width. */
    private static final float HALF = 7;

    /** While the icons stand in a column, everything points to the right instead of up. */
    static boolean sideways;

    private MoodleMotion() {}

    public static void move(GuiGraphics graphics, MoodleStatus status, int x, int y) {
        if (status == null || !SoundConfig.MOODLES_MOVE.get()) return;
        double time = Util.getMillis() / 1000.0;
        // Each icon keeps its own rhythm.
        double own = (x + y) * 1.7;
        if (status == MoodleStatus.CRITICAL) {
            double sway = Math.sin(time * 2.1 + own) * 2.2;
            graphics.pose().translate(sideways ? sway + 2 : 0, sideways ? 0 : sway - 1, 0);
            return;
        }
        double shake = switch (status) {
            case LIGHT -> 0.06;
            case NORMAL -> 0.14;
            case HEAVY -> 0.28;
            default -> 0;
        };
        graphics.pose().translate((Math.sin(time * 17 + own) + Math.sin(time * 26 + own * 2)) * shake * 0.5,
                (Math.sin(time * 20 + own * 3) + Math.sin(time * 29 + own)) * shake * 0.5, 0);
    }

    /** A straight banner that flashes, and grows and shrinks: above the icon, or to its right in a column. */
    public static void ribbon(GuiGraphics graphics, float middle, int bottom, int color) {
        var pose = graphics.pose();
        pose.pushPose();
        if (sideways) {
            // The middle of the icon, then a quarter turn.
            pose.translate(middle, bottom + 5, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
            banner(graphics, 0, -3, color, bottom * 0.9);
        } else {
            banner(graphics, middle, bottom, color, middle * 0.9);
        }
        pose.popPose();
    }

    private static void banner(GuiGraphics graphics, float middle, int bottom, int color, double own) {
        double time = Util.getMillis() / 1000.0;
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;
        float height = RIBBON * (0.8F + 0.2F * (float) Math.sin(time * 2.1 + own));
        float flash = 0.5F + 0.5F * (float) Math.sin(time * 5.2 + own);
        float light = 0.8F + 0.55F * flash;
        float strength = 0.55F + 0.6F * flash;
        var pose = graphics.pose();
        for (int row = 0; row < RIBBON; row++) {
            float fade = (float) Math.pow(1 - row / (float) RIBBON, 1.25) * strength;
            pose.pushPose();
            pose.translate(middle, bottom - (row + 1) * height / RIBBON, 0);
            pose.scale(1, height / RIBBON, 1);
            strip(graphics, -HALF + 1, HALF - 1, shade(red, green, blue, light, fade * 0.95F));
            int hem = shade(red, green, blue, light * 0.55F, fade * 1.1F);
            strip(graphics, -HALF, -HALF + 1, hem);
            strip(graphics, HALF - 1, HALF, hem);
            pose.popPose();
        }
    }

    private static int shade(int red, int green, int blue, float light, float alpha) {
        return Mth.clamp((int) (alpha * 255), 0, 255) << 24 | Mth.clamp((int) (red * light), 0, 255) << 16
                | Mth.clamp((int) (green * light), 0, 255) << 8 | Mth.clamp((int) (blue * light), 0, 255);
    }

    /** One pixel high, with edges between whole pixels. */
    private static void strip(GuiGraphics graphics, float left, float right, int color) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(left, 0, 0);
        pose.scale(right - left, 1, 1);
        graphics.fill(0, 0, 1, 1, color);
        pose.popPose();
    }
}
