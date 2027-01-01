package com.injuryadaptation.heart;

import com.injuryadaptation.Config;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.adinvas.prototype_pain.network.CPRPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The player's circulation. Everything about the heart comes from here, and screens only show it: how fast it beats, the
 * blood pressure that results, and how far it has got towards a standstill. Too little blood, oxygen or warmth, or too
 * much heat, makes it fibrillate. Left alone that ends in a flatline, and a flatline ends in death.
 * A shock starts the heart over, chest compressions push the fibrillation back.
 */
public final class Heart {
    /** What is remembered about a heart. */
    public interface Holder {
        /** How far the fibrillation got, from 0 to 1. At 1 the heart has stopped. */
        float injuryAdaptation$fibrillation();

        void injuryAdaptation$setFibrillation(float progress);

        /** Whether something that passes quickly caused it, like heat or cold, and not a loss of blood. */
        boolean injuryAdaptation$isPassing();

        void injuryAdaptation$setPassing(boolean passing);

        /** Left over from a standstill, 1 right after it. */
        float injuryAdaptation$strain();

        void injuryAdaptation$setStrain(float strain);

        /** 0 at rest, 1 after running for a while. */
        float injuryAdaptation$exertion();

        void injuryAdaptation$setExertion(float exertion);
    }

    public enum Stage { NORMAL, FLUTTERING, FIBRILLATING, QUIVERING, FAILING, FLATLINE }

    public enum Cause { BLOOD, COLD, HEAT, AIR, NONE }

    /** With enough blood again it calms down by itself, but only slowly. */
    private static final float CALMS = 1 / (20.0F * 240);
    /** Once warm, cooled down or breathing again. */
    private static final float PASSES = 1 / (20.0F * 40);
    /** Below this the heart slows down. */
    private static final float SLOWS = 30;
    /** Below this it also loses its rhythm, faster the colder it gets. */
    private static final float TOO_COLD = 28;
    private static final float COLDEST = 23;
    /** From here on heat makes it race, and then lose its rhythm. */
    private static final float TOO_HOT = 42;
    private static final float HOTTEST = 44;
    private static final float SUFFOCATING = 10;
    /** Compressions alone can't get lower than this while there is too little blood. */
    private static final float CPR_LIMIT = 0.25F;
    private static final float STRAIN_FADES = 1 / (20.0F * 300);
    /** From the last oxygen to brain death. The cold stretches it. */
    private static final float BRAIN_LASTS = 20 * 75;
    private static final float COLD_PROTECTS = 0.4F;
    /** How much the rate may change in a tick, so that it climbs and falls instead of jumping. */
    private static final float FASTER = 0.3F;
    private static final float SLOWER = 0.18F;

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

    /** How much of its speed the cold leaves the heart: all of it down to 30 degrees, then less and less. */
    public static float pace(float temperature) {
        return Mth.clamp((temperature - COLDEST) / (SLOWS - COLDEST), 0.15F, 1);
    }

    public static boolean isTooCold(PlayerHealthData health) {
        return health.getTemperature() < TOO_COLD;
    }

    public static boolean isTooHot(PlayerHealthData health) {
        return health.getTemperature() >= TOO_HOT;
    }

    /** What is driving the heart out of its rhythm right now. */
    public static Cause cause(PlayerHealthData health) {
        if (lacksBlood(health)) return Cause.BLOOD;
        if (isTooCold(health)) return Cause.COLD;
        if (isTooHot(health)) return Cause.HEAT;
        return health.getOxygen() <= SUFFOCATING ? Cause.AIR : Cause.NONE;
    }

    /** From the first flutter to the flatline, relative to what the config says for blood loss. */
    private static float duration(PlayerHealthData health, Cause cause) {
        float temperature = health.getTemperature();
        return switch (cause) {
            case COLD -> Mth.clampedLerp(1.8F, 0.45F, (TOO_COLD - temperature) / (TOO_COLD - COLDEST));
            case HEAT -> Mth.clampedLerp(1.5F, 0.6F, (temperature - TOO_HOT) / (HOTTEST - TOO_HOT));
            case AIR -> 0.75F;
            default -> 1;
        };
    }

    public static void tick(ServerPlayer player, PlayerHealthData health) {
        Holder heart = (Holder) health;
        float progress = fibrillation(health);
        int seconds = Config.FIBRILLATION_SECONDS.get();
        boolean running = player.isSprinting() || player.isSwimming();
        heart.injuryAdaptation$setExertion(Mth.clamp(heart.injuryAdaptation$exertion() + (running ? 1 / 200.0F : -1 / 400.0F), 0, 1));
        heart.injuryAdaptation$setStrain(Math.max(0, heart.injuryAdaptation$strain() - STRAIN_FADES));
        if (seconds == 0 || player.isCreative() || player.isSpectator()) {
            if (progress > 0) setFibrillation(health, 0);
            return;
        }
        // The auto pump does the heart's work.
        if (health.getLifeSupportTimer() > 0 || !player.isAlive()) return;
        if (progress >= 1) {
            standstill(health, heart);
            return;
        }
        Cause cause = cause(health);
        if (cause != Cause.NONE) {
            // A passing cause doesn't excuse a loss of blood that started it.
            if (cause == Cause.BLOOD) heart.injuryAdaptation$setPassing(false);
            else if (progress <= 0) heart.injuryAdaptation$setPassing(true);
            float worn = 1 + 0.5F * heart.injuryAdaptation$strain();
            setFibrillation(health, progress + worn / (20.0F * seconds * duration(health, cause)));
        } else if (progress > 0) {
            setFibrillation(health, progress - (heart.injuryAdaptation$isPassing() ? PASSES : CALMS));
        }
    }

    /** Nothing moves the blood any more: the last oxygen is used up within seconds, then the brain dies. */
    private static void standstill(PlayerHealthData health, Holder heart) {
        heart.injuryAdaptation$setStrain(1);
        health.setContiousnessCap(0);
        health.setContiousness(0);
        float oxygen = health.getOxygen();
        health.setOxygen(Math.max(0, oxygen - (oxygen > 50 ? 1 : 0.3F)));
    }

    /** Brain health after another tick of standstill, whatever anything else did to it in the meantime. */
    public static float dyingBrain(float before, float oxygen, float temperature) {
        if (oxygen > 4) return before;
        return Math.max(0, before - 100 / BRAIN_LASTS * (temperature < SLOWS ? COLD_PROTECTS : 1));
    }

    /** The rate that the heart is heading for, given the one Prototype: Pain works out from pain and drugs. */
    public static float goal(float normal, PlayerHealthData health, float fear) {
        float progress = fibrillation(health);
        if (progress >= 1 || normal <= 0) return 0;
        Holder heart = (Holder) health;
        float pace = pace(health.getTemperature());
        float rate = normal + fear + 45 * heart.injuryAdaptation$exertion() + 15 * heart.injuryAdaptation$strain()
                + 0.25F * Math.min(100, health.getAdrenaline())
                // Less blood has to go round faster.
                + 55 * Mth.clamp((4.4F - health.getBloodVolume()) / 1.4F, 0, 1)
                + 45 * Mth.clamp(health.getTemperature() - TOO_HOT, 0, 2);
        rate = Math.min(185, rate);
        if (progress > 0) {
            float racing = Mth.lerp(Math.min(1, progress * 2.5F), rate, Math.max(rate, 205));
            // In the cold it doesn't race first, it only fails.
            rate = Mth.lerp(pace, rate, racing) * Mth.clamp((1 - progress) / 0.3F, 0, 1);
        }
        return Math.max(progress > 0 ? 6 : 0, rate * pace);
    }

    /** One tick closer to that, always smoothly. */
    public static float approach(float rate, float goal, float progress) {
        if (goal > rate) return Math.min(goal, rate + FASTER + (progress > 0 ? 0.2F : 0));
        return Math.max(goal, rate - SLOWER - (progress >= 1 ? 2 : progress > 0.6F ? 0.9F : 0));
    }

    /** The upper blood pressure, about 120 in a healthy body at rest. */
    public static float pressure(PlayerHealthData health) {
        if (hasStopped(health)) return 0;
        float filled = Mth.sqrt(Mth.clamp((health.getBloodVolume() - 2) / 3, 0, 1.2F));
        float rate = health.getBPM();
        float pressure = 118 * filled + 0.22F * (rate - 70);
        // A very slow heart moves too little blood, and a fibrillating one hardly any.
        pressure *= Mth.clamp((rate + 15) / 55, 0.3F, 1);
        return Mth.clamp(pressure * (1 - 0.8F * fibrillation(health)), 0, 210);
    }

    public static float lowerPressure(float pressure) {
        return pressure * 0.64F;
    }

    /** Wounds bleed harder under pressure, and hardly at all once the heart stands still. */
    public static float flow(PlayerHealthData health) {
        return Mth.clamp(0.4F + 0.6F * pressure(health) / 118, 0.15F, 1.25F);
    }

    /** How awake the brain can be with what reaches it. */
    public static float mostConscious(PlayerHealthData health) {
        float progress = fibrillation(health);
        float byRhythm = progress <= 0.5F ? 100 : Math.max(0, 100 * (1 - (progress - 0.5F) / 0.4F));
        float byPressure = Mth.clampedLerp(0, 100, (pressure(health) - 28) / 42);
        return Math.min(Math.min(byRhythm, progress > 0.5F ? 100 : byPressure), 100 - 18 * ((Holder) health).injuryAdaptation$strain());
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
            // Pressing on the chest also moves some air and blood.
            health.setOxygen(Math.min(Math.max(60, health.getOxygen()), health.getOxygen() + relief * 130));
        });
    }
}
