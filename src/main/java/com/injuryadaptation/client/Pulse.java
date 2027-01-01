package com.injuryadaptation.client;

import com.injuryadaptation.heart.Heart;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Turns a heart rate into single beats. */
final class Pulse {
    /** The most the shown rate changes in one tick, 10 beats per minute in a second. */
    private static final float STEADY = 0.5F;
    private float progress;
    private float rate;
    private int beats;
    private float fibrillation;
    private boolean stopped;

    /** True at the tick of a beat. */
    boolean tick(Player player, @Nullable PlayerHealthData health) {
        fibrillation = health == null ? 1 : Heart.fibrillation(health);
        stopped = health == null || hasStopped(player, health);
        if (stopped) {
            rate = 0;
            progress = 0;
            return false;
        }
        // News from the server comes in steps. This climbs and falls evenly between them.
        float gap = health.getBPM() - rate;
        rate = rate <= 0 ? health.getBPM() : Mth.approach(rate, health.getBPM(), Mth.clamp(Math.abs(gap) * 0.06F, 0.15F, STEADY));
        // Fibrillation makes some beats come early and others late.
        float uneven = fibrillation <= 0 ? 1 : 1 + 0.75F * Mth.sin(player.tickCount * 0.31F) * Math.min(1, fibrillation * 5);
        progress += rate / 1200 * uneven;
        if (progress < 1) return false;
        progress -= Mth.floor(progress);
        beats++;
        return true;
    }

    /** The server alone decides that the heart has stopped, so a flat line always means it. */
    static boolean hasStopped(Player player, PlayerHealthData health) {
        return !player.isAlive() || Heart.hasStopped(health);
    }

    /** Counts up with every beat. */
    int beats() {
        return beats;
    }

    float rate() {
        return rate;
    }

    float fibrillation() {
        return fibrillation;
    }

    boolean isStopped() {
        return stopped;
    }

    boolean isAboutToBeat() {
        return progress > 0.78F && progress < 0.92F;
    }
}
