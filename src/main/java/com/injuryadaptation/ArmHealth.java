package com.injuryadaptation;

import net.minecraft.world.entity.player.Player;

/**
 * Turns the working arm's muscle health into a mining speed multiplier.
 */
public final class ArmHealth {
    public static float miningMultiplier(Player player) {
        // getMainArm() already reflects the working-hand switch.
        float health = Math.max(0.0F, Math.min(1.0F, PainBridge.armMuscle(player, player.getMainArm())));
        float min = Config.MIN_ARM_SPEED.get().floatValue();
        return min + (1.0F - min) * health;
    }

    private ArmHealth() {}
}
