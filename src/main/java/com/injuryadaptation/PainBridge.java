package com.injuryadaptation;

import com.injuryadaptation.prosthetic.Prosthetics;
import net.adinvas.prototype_pain.PlayerHealthProvider;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** Reads player condition from Prototype: Pain. */
public final class PainBridge {
    /** Same limit Prototype: Pain uses to block its menu, movement and inventory. */
    private static final float UNCONSCIOUS_AT = 10.0F;

    public static boolean isUnconscious(Player player) {
        return player.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA)
                .map(health -> health.getContiousness() <= UNCONSCIOUS_AT)
                .orElse(false);
    }

    /** 0 = destroyed or missing, 1 = healthy. Upper arm and hand count equally. */
    public static float armMuscle(Player player, HumanoidArm arm) {
        boolean left = arm == HumanoidArm.LEFT;
        Limb upper = left ? Limb.LEFT_ARM : Limb.RIGHT_ARM;
        Limb hand = left ? Limb.LEFT_HAND : Limb.RIGHT_HAND;
        return player.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA)
                .map(health -> (muscle(health, upper) + muscle(health, hand)) / 200.0F)
                .orElse(1.0F);
    }

    /**
     * How usable a limb is: 0 = missing or destroyed, 1 = healthy. Breaks and dislocations
     * halve it, or take a quarter off when splinted.
     */
    public static float condition(Player player, Limb limb) {
        return player.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).map(health -> {
            float value = muscle(health, limb) / 100.0F;
            if (Prosthetics.covering((Prosthetics.Holder) health, limb).isEmpty()
                    && (health.getLimbFracture(limb) > 0 || health.getLimbDislocated(limb) > 0)) {
                value *= health.hasLimbSplint(limb) ? 0.75F : 0.5F;
            }
            return value;
        }).orElse(1.0F);
    }

    public static float hands(Player player) {
        return (condition(player, Limb.LEFT_HAND) + condition(player, Limb.RIGHT_HAND)) / 2;
    }

    public static float feet(Player player) {
        return (condition(player, Limb.LEFT_FOOT) + condition(player, Limb.RIGHT_FOOT)) / 2;
    }

    public static float legs(Player player) {
        return (condition(player, Limb.LEFT_LEG) + condition(player, Limb.RIGHT_LEG)) / 2;
    }

    /** Both arms for climbing. An arm is only as good as its hand, and the other way round. */
    public static float climbing(Player player) {
        float left = Math.min(condition(player, Limb.LEFT_ARM), condition(player, Limb.LEFT_HAND));
        float right = Math.min(condition(player, Limb.RIGHT_ARM), condition(player, Limb.RIGHT_HAND));
        return (left + right) / 2;
    }

    private static float muscle(PlayerHealthData health, Limb limb) {
        return health.isAmputated(limb) ? 0.0F : health.getLimbMuscleHealth(limb);
    }

    private PainBridge() {}
}
