package com.injuryadaptation;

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

    private static float muscle(PlayerHealthData health, Limb limb) {
        return health.isAmputated(limb) ? 0.0F : health.getLimbMuscleHealth(limb);
    }

    private PainBridge() {}
}
