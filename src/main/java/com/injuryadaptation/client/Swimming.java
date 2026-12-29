package com.injuryadaptation.client;

import com.injuryadaptation.Config;
import com.injuryadaptation.PainBridge;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Movement is decided by each player's own client, so this only runs for the local player. */
final class Swimming {
    /** Limbs at or above this condition swim normally. */
    private static final float HEALTHY = 0.9F;
    private static final double SWIM_FORCE = 0.04;
    /** Extra pull when badly hurt. Steady swimming can't beat it, so staying under means drowning. */
    private static final double SINK = 0.012;
    /** What one press of the jump key adds. */
    private static final double KICK = 0.06;
    private static final int KICK_DELAY = 3;

    private static boolean jumpWasDown;
    private static int kickDelay;

    static boolean applies(LocalPlayer player) {
        return player.isInWater() && !player.isPassenger() && !player.getAbilities().flying && !player.isSpectator();
    }

    /** Hands count most, feet a little. */
    static float horizontal(LocalPlayer player) {
        return soften(PainBridge.hands(player) * 0.7F + PainBridge.feet(player) * 0.3F);
    }

    static float vertical(LocalPlayer player) {
        return soften((PainBridge.feet(player) + PainBridge.legs(player)) / 2);
    }

    private static float soften(float condition) {
        float ability = Mth.clamp(condition / HEALTHY, 0.0F, 1.0F);
        return 1.0F - (1.0F - ability) * Config.SWIM_PENALTY.get().floatValue();
    }

    static void tick(LocalPlayer player) {
        boolean jump = player.input.jumping;
        boolean pressed = jump && !jumpWasDown;
        jumpWasDown = jump;
        if (kickDelay > 0) kickDelay--;
        if (!applies(player) || player.onGround()) return;

        float weakness = 1.0F - vertical(player);
        if (weakness <= 0.0F) return;
        Vec3 motion = player.getDeltaMovement();
        double y = motion.y;
        if (jump) y -= SWIM_FORCE * weakness;
        else if (player.input.shiftKeyDown) y += SWIM_FORCE * weakness;
        else if (player.isSwimming()) y *= 1.0 - 0.5 * weakness;
        if (player.isUnderWater() || weakness > 0.6F) y -= SINK * weakness;
        if (pressed && kickDelay == 0) {
            y += KICK;
            kickDelay = KICK_DELAY;
        }
        player.setDeltaMovement(motion.x, y, motion.z);
    }

    private Swimming() {}
}
