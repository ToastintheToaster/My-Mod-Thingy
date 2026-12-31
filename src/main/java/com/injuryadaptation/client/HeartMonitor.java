package com.injuryadaptation.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The circle around a passed out player's heart line. Everything sits on a grid of big square pixels.
 * The line is drawn from left to right again and again, like on a hospital monitor, and the old one fades.
 */
final class HeartMonitor {
    /** How big one of its pixels is. */
    private static final int CELL = 2;
    private static final int WIDEST = 80;
    /** Columns drawn in a second. */
    private static final float SPEED = 17;
    /** Empty columns in front of the pen. */
    private static final int GAP = 2;
    /** One beat, column by column. Up is positive. */
    private static final float[] BEAT = {1, -0.38F, 0.08F, 0, 0.12F, 0.2F, 0.1F, 0};

    private static final float[] LINE = new float[WIDEST];
    private static final boolean[] DRAWN = new boolean[WIDEST];
    private static int pen;
    private static float ahead;
    private static long last;
    private static int beats;
    private static int sinceBeat = BEAT.length;

    private HeartMonitor() {}

    static void clear() {
        java.util.Arrays.fill(DRAWN, false);
        pen = 0;
        ahead = 0;
        last = 0;
        beats = Heartbeat.beats();
        sinceBeat = BEAT.length;
    }

    /** Down is how far below the middle of the screen. Radius and thickness in pixels of the screen, brain and strength from 0 to 1. */
    static void draw(GuiGraphics graphics, int down, float radius, float thick, float brain, float strength, float pulse, int color, float alpha) {
        int half = Mth.clamp(Mth.floor(radius / CELL) - 3, 4, WIDEST / 2);
        advance(half * 2, strength);
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + down;
        ring(graphics, x, y, (radius + pulse * 2.5F) / CELL, (thick + pulse * 1.5F) / CELL, brain, color, (0.7F + 0.3F * pulse) * alpha, 0.2F * alpha);
        if (pulse > 0.02F) ring(graphics, x, y, (radius + (1 - pulse) * 16) / CELL + 2, 1, 1, color, pulse * 0.3F * alpha, 0);
        line(graphics, x, y, half, radius / CELL * 0.5F, color, alpha);
    }

    private static void advance(int width, float strength) {
        long now = Util.getMillis();
        ahead += last == 0 ? 0 : Math.min(0.25F, (now - last) / 1000.0F) * SPEED;
        last = now;
        if (pen >= width) pen = 0;
        for (; ahead >= 1; ahead--) {
            if (beats != Heartbeat.beats()) {
                beats = Heartbeat.beats();
                sinceBeat = 0;
            }
            float value = 0;
            if (sinceBeat < BEAT.length) value = BEAT[sinceBeat++] * strength;
            // The small bump before each beat.
            else if (Heartbeat.isAboutToBeat()) value = 0.12F * strength;
            LINE[pen] = value;
            DRAWN[pen] = true;
            pen = (pen + 1) % width;
            for (int i = 0; i < GAP; i++) DRAWN[(pen + i) % width] = false;
        }
    }

    private static void line(GuiGraphics graphics, int x, int y, int half, float height, int color, float alpha) {
        int width = half * 2;
        int before = 0;
        for (int i = 0; i < width; i++) {
            if (!DRAWN[i]) {
                before = 0;
                continue;
            }
            int now = -Math.round(LINE[i] * height);
            // Straight up or down from the end of the last column, so the line never breaks.
            int from = i > 0 && DRAWN[i - 1] ? before : now;
            int top = Math.min(from, now);
            int bottom = Math.max(from, now);
            before = now;
            float age = Math.floorMod(pen - 1 - i, width) / (float) width;
            cells(graphics, x, y, i - half, top, i - half + 1, bottom + 1, color, alpha * (1 - 0.82F * age));
        }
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
