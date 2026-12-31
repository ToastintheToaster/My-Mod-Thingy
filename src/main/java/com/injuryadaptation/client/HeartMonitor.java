package com.injuryadaptation.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The circle around a passed out player's heart line. Everything sits on a grid of big square pixels.
 * The line is drawn from left to right again and again, like on a hospital monitor, and the old one fades.
 */
final class HeartMonitor {
    /** How big one of its pixels is. */
    private static final int CELL = 2;
    private static final HeartLine LINE = new HeartLine(Heartbeat.PULSE);

    private HeartMonitor() {}

    static void clear() {
        LINE.clear();
    }

    /** Down is how far below the middle of the screen. Radius and thickness in pixels of the screen, brain and strength from 0 to 1. */
    static void draw(GuiGraphics graphics, int down, float radius, float thick, float brain, float strength, float pulse, int color, float alpha) {
        int half = Mth.clamp(Mth.floor(radius / CELL) - 3, 4, 40);
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + down;
        ring(graphics, x, y, (radius + pulse * 2.5F) / CELL, (thick + pulse * 1.5F) / CELL, brain, color, (0.7F + 0.3F * pulse) * alpha, 0.2F * alpha);
        if (pulse > 0.02F) ring(graphics, x, y, (radius + (1 - pulse) * 16) / CELL + 2, 1, 1, color, pulse * 0.3F * alpha, 0);
        LINE.draw(graphics, x, y, CELL, half, radius / CELL * 0.5F, strength, color, alpha);
    }

    /** Clockwise from the top. What is missing of the ring still shows faintly. */
    private static void ring(GuiGraphics graphics, int x, int y, float radius, float thick, float part, int color, float alpha, float rest) {
        int reach = Mth.ceil(radius + thick);
        float inner = radius - thick / 2;
        float outer = radius + thick / 2;
        for (int row = -reach; row < reach; row++) {
            int start = -reach;
            float now = 0;
            for (int column = -reach; column <= reach; column++) {
                float dx = column + 0.5F;
                float dy = row + 0.5F;
                float distance = Mth.sqrt(dx * dx + dy * dy);
                float next = 0;
                if (column < reach && distance >= inner && distance < outer) {
                    double turn = Math.atan2(dx, -dy) / (Math.PI * 2);
                    next = (turn < 0 ? turn + 1 : turn) < part ? alpha : rest;
                }
                if (next == now) continue;
                cells(graphics, x, y, start, row, column, row + 1, color, now);
                start = column;
                now = next;
            }
        }
    }

    private static void cells(GuiGraphics graphics, int x, int y, int left, int top, int right, int bottom, int color, float alpha) {
        int a = (int) (Mth.clamp(alpha, 0, 1) * 255);
        if (a < 2) return;
        graphics.fill(x + left * CELL, y + top * CELL, x + right * CELL, y + bottom * CELL, 500, a << 24 | color);
    }
}
