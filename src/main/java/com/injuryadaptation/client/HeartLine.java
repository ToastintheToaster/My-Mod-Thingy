package com.injuryadaptation.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** The line of a heart monitor on a grid of square pixels, drawn from left to right again and again while the old one fades. */
final class HeartLine {
    private static final int WIDEST = 80;
    /** Columns drawn in a second. */
    private static final float SPEED = 17;
    /** Empty columns in front of the pen. */
    private static final int GAP = 2;
    /** One beat, column by column. Up is positive. */
    private static final float[] BEAT = {1, -0.38F, 0.08F, 0, 0.12F, 0.2F, 0.1F, 0};

    private final Pulse pulse;
    private final float[] line = new float[WIDEST];
    private final boolean[] drawn = new boolean[WIDEST];
    private int pen;
    private float ahead;
    private long last;
    private int beats;
    private int sinceBeat = BEAT.length;
    private int columns;

    HeartLine(Pulse pulse) {
        this.pulse = pulse;
        clear();
    }

    void clear() {
        java.util.Arrays.fill(drawn, false);
        pen = 0;
        ahead = 0;
        last = 0;
        beats = pulse.beats();
        sinceBeat = BEAT.length;
    }

    /** Half is half the width in cells, height the height of a full beat in cells. */
    void draw(GuiGraphics graphics, int x, int y, int cell, int half, float height, float strength, int color, float alpha) {
        int width = Math.min(WIDEST, half * 2);
        advance(width, strength);
        int before = 0;
        for (int i = 0; i < width; i++) {
            if (!drawn[i]) {
                before = 0;
                continue;
            }
            int now = -Math.round(line[i] * height);
            // Straight up or down from the end of the last column, so the line never breaks.
            int from = i > 0 && drawn[i - 1] ? before : now;
            int top = Math.min(from, now);
            int bottom = Math.max(from, now);
            before = now;
            float age = Math.floorMod(pen - 1 - i, width) / (float) width;
            int a = (int) (Mth.clamp(alpha * (1 - 0.82F * age), 0, 1) * 255);
            if (a < 2) continue;
            int left = x + (i - half) * cell;
            graphics.fill(left, y + top * cell, left + cell, y + (bottom + 1) * cell, 500, a << 24 | color);
        }
    }

    private void advance(int width, float strength) {
        long now = Util.getMillis();
        ahead += last == 0 ? 0 : Math.min(0.25F, (now - last) / 1000.0F) * SPEED;
        last = now;
        if (pen >= width) pen = 0;
        for (; ahead >= 1; ahead--) {
            line[pen] = next(strength);
            drawn[pen] = true;
            pen = (pen + 1) % width;
            for (int i = 0; i < GAP; i++) drawn[(pen + i) % width] = false;
        }
    }

    private float next(float strength) {
        columns++;
        if (beats != pulse.beats()) {
            beats = pulse.beats();
            sinceBeat = 0;
        }
        float beat = 0;
        if (sinceBeat < BEAT.length) beat = BEAT[sinceBeat++];
        // The small bump before each beat. A fibrillating heart has none.
        else if (pulse.isAboutToBeat() && pulse.fibrillation() <= 0) beat = 0.12F;
        if (pulse.isStopped()) return 0;
        float gone = pulse.fibrillation();
        if (gone <= 0) return beat * strength;
        // First uneven beats, then a wild tremble that gets finer until nothing is left.
        float beating = Mth.clamp((0.55F - gone) / 0.35F, 0, 1);
        float tremble = Mth.sin(columns * 1.9F) * 0.55F + Mth.sin(columns * 1.13F + 0.7F) * 0.5F + Mth.sin(columns * 0.41F) * 0.35F;
        float wild = Math.min(gone * 1.3F, 0.62F) * Mth.clamp((1 - gone) / 0.45F, 0.1F, 1);
        return beat * strength * beating + tremble * wild;
    }
}
