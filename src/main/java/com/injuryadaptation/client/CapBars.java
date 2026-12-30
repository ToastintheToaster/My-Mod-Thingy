package com.injuryadaptation.client;

import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** Marks the part of the skin and muscle bars that can't heal: glowing embers for burns, ice for frostbite. */
final class CapBars {
    /** Where Prototype: Pain draws its bars, from empty to full. */
    private static final int LEFT = 66;
    private static final int WIDTH = 41;
    private static final int SKIN_Y = 158;
    private static final int MUSCLE_Y = 166;

    private CapBars() {}

    static void draw(GuiGraphics graphics, PlayerHealthData health, Limb limb) {
        float burn = Wounds.burn(health, limb);
        float frost = Wounds.frostbite(health, limb);
        if (burn + frost < 1) return;
        float severity = Math.min(100, burn + frost);
        float burnShare = burn / (burn + frost);
        bar(graphics, SKIN_Y, 100 - Wounds.skinCap(severity), burnShare);
        bar(graphics, MUSCLE_Y, 100 - Wounds.muscleCap(severity), burnShare);
    }

    private static void bar(GuiGraphics graphics, int y, float lost, float burnShare) {
        int right = LEFT + WIDTH;
        int length = Math.max(1, Math.round(WIDTH * lost / 100));
        int left = right - length;
        int burning = Math.round(length * burnShare);
        for (int x = left; x < right; x++) {
            boolean ember = x - left < burning;
            for (int row = 0; row < 2; row++) graphics.fill(x, y + row, x + 1, y + row + 1, ember ? ember(x, row) : ice(x, row));
        }
        // A bright notch where healing stops.
        graphics.fill(left, y - 1, left + 1, y + 3, burning > 0 ? 0xFFFFC04A : 0xFFE6FAFF);
    }

    private static int ember(int x, int row) {
        float glow = flicker(x, row, 110);
        return FastColor.ARGB32.lerp(glow, 0xFFB81408, 0xFFFF8A1C);
    }

    private static int ice(int x, int row) {
        float shine = flicker(x, row, 450);
        return FastColor.ARGB32.lerp(shine, 0xFF2368D8, 0xFF7CCBFF);
    }

    private static float flicker(int x, int row, int speed) {
        return (Mth.murmurHash3Mixer((int) (Util.getMillis() / speed) * 97 + x * 31 + row * 7) & 255) / 255.0F;
    }
}
