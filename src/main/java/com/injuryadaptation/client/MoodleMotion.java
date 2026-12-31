package com.injuryadaptation.client;

import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** How status icons move, and the ribbon that streams up from critical ones. */
public final class MoodleMotion {
    private static final int RIBBON = 30;

    private MoodleMotion() {}

    public static void move(GuiGraphics graphics, MoodleStatus status, int x) {
        if (status == null) return;
        double time = Util.getMillis() / 1000.0;
        // Each icon keeps its own rhythm.
        double own = x * 1.7;
        if (status == MoodleStatus.CRITICAL) {
            graphics.pose().translate(0, Math.sin(time * 2.1 + own) * 2.2 - 1, 0);
            return;
        }
        double shake = switch (status) {
            case LIGHT -> 0.18;
            case NORMAL -> 0.4;
            case HEAVY -> 0.8;
            default -> 0;
        };
        graphics.pose().translate((Math.sin(time * 31 + own) + Math.sin(time * 47 + own * 2)) * shake * 0.5,
                (Math.sin(time * 37 + own * 3) + Math.sin(time * 53 + own)) * shake * 0.5, 0);
    }

    /** Wide where it leaves the icon, thinner and fainter the higher it gets, waving all the way up. */
    public static void ribbon(GuiGraphics graphics, float middle, int bottom, int color) {
        double time = Util.getMillis() / 1000.0;
        double own = middle * 0.9;
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;
        var pose = graphics.pose();
        for (int row = 0; row < RIBBON; row++) {
            float up = row / (float) RIBBON;
            double wave = Math.sin(row * 0.33 - time * 3.4 + own) * up * 3.2 + Math.sin(row * 0.13 - time * 1.7 + own) * up * 1.6;
            float half = Mth.lerp(up, 7.2F, 2.6F);
            float fade = (float) Math.pow(1 - up, 1.25);
            // Bands of light run up the cloth.
            float light = 1.05F + 0.4F * (float) Math.sin(row * 0.5 - time * 6 + own);
            int body = shade(red, green, blue, light, fade * 0.72F);
            int hem = shade(red, green, blue, light * 0.55F, fade * 0.9F);
            pose.pushPose();
            pose.translate(middle + wave, bottom - row - 1, 0);
            strip(graphics, -half, half, body);
            strip(graphics, -half, -half + 1, hem);
            strip(graphics, half - 1, half, hem);
            pose.popPose();
        }
        // Sparks that come loose from it.
        for (int i = 0; i < 4; i++) {
            double life = (time * 0.55 + i * 0.27 + own * 0.1) % 1;
            float alpha = (float) (Math.sin(life * Math.PI) * 0.8);
            pose.pushPose();
            pose.translate(middle + Math.sin(i * 2.4 + life * 5) * (3 + life * 5), bottom - 4 - life * (RIBBON + 8), 0);
            graphics.fill(0, 0, 1, 1, shade(red, green, blue, 1.9F, alpha));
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
