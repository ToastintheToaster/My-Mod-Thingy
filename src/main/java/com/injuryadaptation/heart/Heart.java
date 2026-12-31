package com.injuryadaptation.heart;

import com.injuryadaptation.Config;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.adinvas.prototype_pain.network.CPRPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Too little blood makes the heart quiver instead of pump. Left alone that ends in a flatline.
 * A shock starts it over, chest compressions push it back.
 */
public final class Heart {
    /** How far the fibrillation got, from 0 to 1. At 1 the heart has stopped. */
    public interface Holder {
        float injuryAdaptation$fibrillation();

        void injuryAdaptation$setFibrillation(float progress);

        /** Whether heat alone caused it. */
        boolean injuryAdaptation$isOverheated();

        void injuryAdaptation$setOverheated(boolean overheated);
    }

    public enum Stage { NORMAL, FLUTTERING, FIBRILLATING, QUIVERING, FAILING, FLATLINE }

    /** With enough blood again it calms down by itself, but only slowly. */
    private static final float CALMS = 1 / (20.0F * 240);
    /** Below the first the heart slows down, at the second it stops. */
    private static final float COLD = 32.5F;
    private static final float FROZEN = 27;
    /** From the first on heat makes it fibrillate, below the second that stops again within half a minute. */
    private static final float HOT = 41;
    private static final float COOLED = 40.5F;
    private static final float COOLS = 1 / (20.0F * 30);
    /** Compressions alone can't get lower than this while there is too little blood. */
    private static final float CPR_LIMIT = 0.25F;

    private Heart() {}

    public static float fibrillation(PlayerHealthData health) {
        return ((Holder) health).injuryAdaptation$fibrillation();
    }

    public static void setFibrillation(PlayerHealthData health, float progress) {
        ((Holder) health).injuryAdaptation$setFibrillation(Mth.clamp(progress, 0, 1));
    }

    public static boolean hasStopped(PlayerHealthData health) {
        return fibrillation(health) >= 1;
    }

    public static Stage stage(PlayerHealthData health) {
        float progress = fibrillation(health);
        if (progress <= 0) return Stage.NORMAL;
        if (progress >= 1) return Stage.FLATLINE;
        return Stage.values()[1 + Math.min(3, (int) (progress * 4))];
    }

    public static boolean lacksBlood(PlayerHealthData health) {
        return health.getBloodVolume() <= Config.FIBRILLATION_BLOOD.get();
    }

    /** 1 while warm enough, 0 when frozen to a standstill. */
    public static float warmth(float temperature) {
        return Mth.clamp((temperature - FROZEN) / (COLD - FROZEN), 0, 1);
    }

    public static boolean isFrozen(PlayerHealthData health) {
        return health.getTemperature() <= FROZEN;
    }

    public static boolean isTooHot(PlayerHealthData health) {
        return health.getTemperature() >= HOT;
    }

    public static void tick(ServerPlayer player, PlayerHealthData health) {
        float progress = fibrillation(health);
        int seconds = Config.FIBRILLATION_SECONDS.get();
        if (seconds == 0 || player.isCreative() || player.isSpectator()) {
            if (progress > 0) setFibrillation(health, 0);
            return;
        }
        // The auto pump does the heart's work.
        if (progress >= 1 || health.getLifeSupportTimer() > 0) return;
        Holder heart = (Holder) health;
        float step = 1 / (20.0F * seconds);
        if (isFrozen(health)) {
            setFibrillation(health, 1);
        } else if (lacksBlood(health)) {
            heart.injuryAdaptation$setOverheated(false);
            setFibrillation(health, progress + step);
        } else if (isTooHot(health)) {
            if (progress <= 0) heart.injuryAdaptation$setOverheated(true);
            // Faster the hotter it is.
            setFibrillation(health, progress + step * Mth.clamp(0.6F + (health.getTemperature() - HOT) * 0.6F, 0.6F, 1.5F));
        } else if (progress > 0) {
            boolean heat = heart.injuryAdaptation$isOverheated();
            if (!heat || health.getTemperature() < COOLED) setFibrillation(health, progress - (heat ? COOLS : CALMS));
        }
    }

    /** What the heart rate becomes. Races, turns chaotic, then fades. */
    public static float rate(float normal, float progress, int time) {
        if (progress <= 0) return normal;
        if (progress >= 1) return 0;
        float restless = Mth.sin(time * 0.37F) + Mth.sin(time * 0.23F + 1.3F) * 0.8F;
        float racing = normal + 50 * Math.min(1, progress * 6) + 12 * restless;
        float chaos = 190 + 32 * restless;
        float rate = Mth.lerp(Mth.clamp((progress - 0.2F) / 0.3F, 0, 1), racing, chaos);
        return Math.max(8, rate * Mth.clamp((1 - progress) / 0.25F, 0, 1));
    }

    /** The brain gets less and less blood in the second half. */
    public static float mostConscious(float progress) {
        return progress <= 0.5F ? 100 : Math.max(0, 100 * (1 - (progress - 0.5F) / 0.4F));
    }

    /** A chest compression in Prototype: Pain's CPR minigame. */
    public static void compress(ServerPlayer helper, Player target, CPRPacket.Success success) {
        if (target.distanceToSqr(helper) > 25) return;
        Wounds.health(target).ifPresent(health -> {
            float progress = fibrillation(health);
            if (progress <= 0) return;
            float relief = switch (success) {
                case HIGH -> 0.035F;
                case MEDIUM -> 0.018F;
                case LOW -> 0.005F;
            };
            float least = lacksBlood(health) ? Math.min(progress, CPR_LIMIT) : 0;
            setFibrillation(health, Math.max(least, progress - relief));
        });
    }
}
