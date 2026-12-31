package com.injuryadaptation.client;

import com.injuryadaptation.heart.Heart;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The heart rate in the health menu, next to a little beating heart. */
final class HeartRate {
    private static final int X = 48;
    private static final int Y = 92;
    private static final String[] HEART = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};

    private HeartRate() {}

    static void draw(GuiGraphics graphics, PlayerHealthData health) {
        var font = Minecraft.getInstance().font;
        long time = Util.getMillis();
        Heart.Stage stage = Heart.stage(health);
        int rate = Heart.hasStopped(health) ? 0 : Math.round(health.getBPM());
        boolean bad = stage != Heart.Stage.NORMAL || rate < 45 || rate > 140;
        boolean hidden = bad && time / 160 % 2 == 0;
        int color = bad ? 0xFFFF3030 : 0xFFFFFFFF;
        // Swells with every beat, trembles while fibrillating.
        double beat = rate == 0 ? 0 : time % (60000.0 / rate) / (60000.0 / rate);
        int swell = stage.ordinal() >= Heart.Stage.FIBRILLATING.ordinal() ? (int) (time / 45 % 2) : beat < 0.22 && rate > 0 ? 1 : 0;
        for (int row = 0; row < HEART.length; row++) {
            for (int column = 0; column < 7; column++) {
                if (HEART[row].charAt(column) == '#') {
                    graphics.fill(X + column, Y + row - swell, X + column + 1, Y + row - swell + 1, rate == 0 ? 0xFF6A6A6A : 0xFFE02828);
                }
            }
        }
        if (!hidden) graphics.drawString(font, String.valueOf(rate), X + 10, Y - 1, color);
        graphics.pose().pushPose();
        graphics.pose().translate(X + 10, Y + 9, 0);
        graphics.pose().scale(0.7F, 0.7F, 1);
        graphics.drawString(font, "BPM", 0, 0, color);
        graphics.pose().popPose();
    }
}
