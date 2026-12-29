package com.injuryadaptation.client;

import com.injuryadaptation.Ledge;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.WorkingHand;
import java.util.OptionalDouble;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Hold jump in the air near a ledge to grab it, press jump again to climb, sneak to let go.
 * Jumping at a low obstacle vaults it. Weak arms and hands make every action cost more.
 */
final class Climbing {
    enum State { NONE, HANGING, CLIMBING, VAULTING }

    static final float MAX_STAMINA = 100.0F;
    private static final float HANG_COST = 0.5F;
    private static final float CLIMB_COST = 15.0F;
    private static final float VAULT_COST = 10.0F;
    private static final float REGEN = 1.0F;
    private static final int REGEN_DELAY = 20;
    /** Below this, arms can't hold the body's weight. */
    private static final float MIN_ARMS = 0.15F;
    /** Feet below the ledge while hanging. */
    private static final double HANG_DEPTH = 1.8;

    static State state = State.NONE;
    static float stamina = MAX_STAMINA;
    private static double ledge;
    private static Direction facing = Direction.NORTH;
    private static int stateTicks;
    private static int grabDelay;
    private static int restTicks;
    private static boolean jumpWasDown;

    static void reset() {
        state = State.NONE;
        stamina = MAX_STAMINA;
        grabDelay = 0;
    }

    /** Movement keys are ignored while attached to a ledge. */
    static boolean lockMovement() {
        return state == State.HANGING || state == State.CLIMBING;
    }

    static void tick(LocalPlayer player) {
        boolean jump = player.input.jumping;
        boolean pressed = jump && !jumpWasDown;
        jumpWasDown = jump;
        if (grabDelay > 0) grabDelay--;
        stateTicks++;

        float arms = PainBridge.climbing(player);
        boolean able = arms >= MIN_ARMS && player.isAlive() && !PainBridge.isUnconscious(player) && !player.isSpectator()
                && !player.getAbilities().flying && !player.isPassenger() && !player.isFallFlying()
                && !player.isInWater() && !player.isInLava() && !player.onClimbable();
        if (!able) {
            if (state != State.NONE) end(player);
        } else {
            switch (state) {
                case NONE -> start(player, arms, jump, pressed);
                case HANGING -> hang(player, arms, pressed);
                case CLIMBING -> climb(player, arms);
                case VAULTING -> vault(player);
            }
        }

        restTicks = state == State.NONE && player.onGround() ? restTicks + 1 : 0;
        if (restTicks > REGEN_DELAY) stamina = Math.min(MAX_STAMINA, stamina + REGEN * (0.5F + 0.5F * arms));
    }

    private static float cost(float base, float arms) {
        return base / Mth.clamp(arms, MIN_ARMS, 1.0F);
    }

    private static void start(LocalPlayer player, float arms, boolean jump, boolean pressed) {
        Vec3 motion = player.getDeltaMovement();
        if (pressed && motion.y > 0.0 && player.input.forwardImpulse > 0.0F && stamina >= cost(VAULT_COST, arms)) {
            // The jump itself has already lifted the player a little this tick.
            OptionalDouble low = Ledge.find(player, 0.1, 1.3);
            double height = low.isPresent() ? low.getAsDouble() - player.yo : 0.0;
            if (height > 1.2 || (height > 0.6 && player.isSprinting())) {
                begin(player, State.VAULTING, low.getAsDouble());
                stamina -= cost(VAULT_COST, arms);
                double lift = Math.sqrt(0.16 * Math.max(0.1, ledge + 0.15 - player.getY())) * 1.1;
                player.setDeltaMovement(motion.x, Math.max(motion.y, lift), motion.z);
                return;
            }
        }
        // Weak arms can only stop shorter falls.
        if (jump && !player.onGround() && motion.y < 0.1 && grabDelay == 0 && stamina > 10.0F
                && player.fallDistance < 4.0F + 8.0F * arms) {
            // Reach grows with speed so a fast fall can't skip past the ledge between ticks.
            OptionalDouble high = Ledge.find(player, 1.4, 2.2 + Math.max(0.0, -motion.y - 0.6));
            if (high.isPresent()) {
                begin(player, State.HANGING, high.getAsDouble());
                player.resetFallDistance();
                player.setDeltaMovement(holdMotion(player));
                ((WorkingHand.Holder) player).injuryAdaptation$setHanging(true);
            }
        }
    }

    private static void begin(LocalPlayer player, State next, double height) {
        state = next;
        stateTicks = 0;
        ledge = height;
        facing = player.getDirection();
    }

    private static void hang(LocalPlayer player, float arms, boolean pressed) {
        stamina -= cost(HANG_COST, arms);
        if (stamina <= 0.0F || player.input.shiftKeyDown || Ledge.find(player, 1.0, 3.0).isEmpty()) {
            stamina = Math.max(0.0F, stamina);
            end(player);
            grabDelay = 15;
            return;
        }
        // A tick late on purpose: the server checks for the ledge, so it needs our new position first.
        if (stateTicks == 1) Network.sendLedge(true);
        player.resetFallDistance();
        player.setDeltaMovement(holdMotion(player));
        if (pressed && stateTicks > 4 && stamina >= cost(CLIMB_COST, arms)) {
            stamina -= cost(CLIMB_COST, arms);
            state = State.CLIMBING;
            stateTicks = 0;
        }
    }

    /** Settles the player at hanging height; the slight push keeps them against the wall. */
    private static Vec3 holdMotion(LocalPlayer player) {
        double lift = Mth.clamp(ledge - HANG_DEPTH - player.getY(), -0.2, 0.2);
        return new Vec3(facing.getStepX() * 0.05, lift, facing.getStepZ() * 0.05);
    }

    private static void climb(LocalPlayer player, float arms) {
        player.resetFallDistance();
        if (player.getY() >= ledge) {
            player.setDeltaMovement(facing.getStepX() * 0.25, 0.0, facing.getStepZ() * 0.25);
            end(player);
            grabDelay = 10;
        } else if (stateTicks > 40) {
            end(player);
            grabDelay = 15;
        } else {
            double speed = Math.min(0.12 + 0.1 * arms, ledge + 0.05 - player.getY());
            player.setDeltaMovement(facing.getStepX() * 0.02, speed, facing.getStepZ() * 0.02);
        }
    }

    private static void vault(LocalPlayer player) {
        if (stateTicks > 14 || (player.onGround() && stateTicks > 2)) {
            state = State.NONE;
        } else if (player.getY() >= ledge - 0.02) {
            Vec3 motion = player.getDeltaMovement();
            double x = facing.getStepX() * 0.25;
            double z = facing.getStepZ() * 0.25;
            player.setDeltaMovement(Math.abs(x) > Math.abs(motion.x) ? x : motion.x, motion.y,
                    Math.abs(z) > Math.abs(motion.z) ? z : motion.z);
        }
    }

    private static void end(LocalPlayer player) {
        if (state == State.HANGING || state == State.CLIMBING) {
            ((WorkingHand.Holder) player).injuryAdaptation$setHanging(false);
            Network.sendLedge(false);
        }
        state = State.NONE;
    }

    private Climbing() {}
}
