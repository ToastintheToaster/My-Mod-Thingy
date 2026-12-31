package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.rope.RopeEntity;
import com.injuryadaptation.rope.Ropes;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Holding on to a rope: forward and back climb, left and right swing, jump leaps off and sneak lets go. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class RopeClimbing {
    /** From the feet to the hands. */
    private static final double HANDS = 1.45;
    private static final double REACH = 0.7;
    private static final float WEAKEST = 0.12F;
    @Nullable private static RopeEntity rope;
    /** How far down the rope the hands are. Negative while climbing over the edge it hangs from. */
    private static float along;
    private static int cooldown;
    private static boolean jumpHeld;
    private static int rustle;

    private RopeClimbing() {}

    public static boolean isClimbing() {
        return rope != null;
    }

    /** Also works for other players, by whether they hang next to a rope. */
    public static boolean isOnRope(AbstractClientPlayer player) {
        if (player instanceof LocalPlayer) return rope != null;
        if (player.onGround() || player.getAbilities().flying) return false;
        for (RopeEntity near : Ropes.in(player.level())) if (near.body.closest(player.position().add(0, HANDS, 0), 0.5) >= 0) return true;
        return false;
    }

    private static float arms(LocalPlayer player) {
        return Math.max(PainBridge.armMuscle(player, HumanoidArm.LEFT), PainBridge.armMuscle(player, HumanoidArm.RIGHT));
    }

    private static boolean canHold(LocalPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger() && !player.isFallFlying()
                && !PainBridge.isUnconscious(player) && arms(player) > WEAKEST;
    }

    // Last, so this has the final say about where the player goes.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        if (cooldown > 0) cooldown--;
        Input input = event.getInput();
        boolean jumped = input.jumping && !jumpHeld;
        jumpHeld = input.jumping;
        if (rope == null) {
            if (cooldown > 0 || player.onGround() || input.shiftKeyDown || !canHold(player)) return;
            grab(player);
            if (rope == null) return;
        }
        if (!rope.isAlive() || rope.level() != player.level() || !canHold(player)) {
            letGo(20);
            return;
        }
        climb(player, input, jumped);
    }

    private static void grab(LocalPlayer player) {
        Vec3 hands = player.position().add(0, HANDS, 0);
        for (RopeEntity near : Ropes.in(player.level())) {
            float spot = near.body.closest(hands, REACH);
            if (spot < 0.4F) continue;
            rope = near;
            along = spot;
            // The rope takes over the speed the player came with.
            near.body.push(spot, player.getDeltaMovement().multiply(0.7, 0, 0.7));
            player.playSound(SoundEvents.WOOL_STEP, 0.8F, 0.8F);
            Network.sendHold(near.getId());
            return;
        }
    }

    private static void climb(LocalPlayer player, Input input, boolean jumped) {
        float strength = arms(player);
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        if (input.shiftKeyDown) {
            player.setDeltaMovement(rope.body.speed(along));
            letGo(12);
            return;
        }
        if (jumped) {
            Vec3 swing = rope.body.speed(along);
            letGo(12);
            player.setDeltaMovement(swing.x * 1.3 + look.x * 0.28, 0.42, swing.z * 1.3 + look.z * 0.28);
            input.jumping = false;
            return;
        }
        float before = along;
        if (input.up) along -= 0.04F + 0.1F * strength;
        if (input.down) along += 0.22F;
        boolean open = player.level().noCollision(player, player.getDimensions(player.getPose())
                .makeBoundingBox(rope.position().add(0, 0.15, 0)));
        along = Mth.clamp(along, open ? -1.75F : 0.5F, Math.max(0.6F, rope.body.length() - 0.1F));
        if (input.down && player.onGround() && along > 1) {
            letGo(10);
            return;
        }
        float side = (input.left ? 1 : 0) - (input.right ? 1 : 0);
        if (side != 0 && along > 1) rope.body.push(along, new Vec3(look.z, 0, -look.x).scale(side * 0.02));

        Vec3 hands = along >= 0 ? rope.body.along(along) : rope.position().add(0, -along, 0);
        Vec3 way = hands.add(0, -HANDS, 0).subtract(player.position());
        if (way.length() > 2.6) {
            letGo(15);
            return;
        }
        if (along <= -1.7F) {
            letGo(15);
            player.setDeltaMovement(look.x * 0.22, 0.12, look.z * 0.22);
            return;
        }
        player.setDeltaMovement(way.length() > 0.7 ? way.normalize().scale(0.7) : way);
        player.resetFallDistance();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = false;
        if (Math.abs(along - before) > 0.01F && ++rustle % 7 == 0) player.playSound(SoundEvents.WOOL_STEP, 0.4F, 0.9F);
    }

    private static void letGo(int ticks) {
        if (rope != null) Network.sendHold(-1);
        rope = null;
        cooldown = ticks;
    }

    /** Knocked off by the server. */
    public static void slip() {
        rope = null;
        cooldown = 45;
    }
}
