package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.Registry;
import com.injuryadaptation.rope.RopeEntity;
import com.injuryadaptation.rope.Ropes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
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
    /** How far down the rope the hands are. */
    private static float along;
    private static final float HIGHEST = 0.35F;
    /** How far the middle of the body may be from the rope, best first. */
    private static final double[] OUT = {0.36, 0.48, 0.62};
    private static final int TAKES = 20;
    /** From the rope to the body. */
    private static Vec3 side = new Vec3(0, 0, 1);
    /** Where the feet go at the top. */
    @Nullable private static Vec3 standing;
    private static int pulling;
    /** How long the hook has been worked on. */
    private static int taking;
    private static boolean taken;
    private static int cooldown;
    private static boolean jumpHeld;
    /** The one just let go of isn't grabbed again in the same fall, only by using it. */
    @Nullable private static RopeEntity left;
    private static int held;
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

    static float arms(LocalPlayer player) {
        return Math.max(PainBridge.armMuscle(player, HumanoidArm.LEFT), PainBridge.armMuscle(player, HumanoidArm.RIGHT));
    }

    static boolean canHold(LocalPlayer player) {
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
        if (left != null && (player.onGround() || player.isInWater() || !left.isAlive())) left = null;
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
            if (spot < 0.4F || near == left) continue;
            hold(player, near, spot);
            return;
        }
    }

    /** Use on a rope grabs it, also while standing next to it or above it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!event.isUseItem() || player == null) return;
        if (taken || rope == null && player.isShiftKeyDown() && Ropes.hookAimedAt(player) != null) {
            // Nothing else happens there while the hook is being taken out, nor with the rope just won back until the key is let go.
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (rope != null) {
            // The rope item can still make it longer.
            if (player.getMainHandItem().is(Registry.ROPE.get()) || player.getOffhandItem().is(Registry.ROPE.get())) return;
        } else {
            if (player.getMainHandItem().is(Registry.ROPE.get()) || player.isShiftKeyDown() || cooldown > 0 || !canHold(player)) return;
            RopeEntity aimed = Ropes.aimedAt(player);
            float spot = aimed == null ? -1 : aimed.body.closest(player.position().add(0, HANDS, 0), 2.4);
            if (spot < 0) return;
            hold(player, aimed, Math.max(0.5F, spot));
            // Off the floor, so it doesn't count as having climbed down.
            along = Math.max(0.5F, along - 0.3F);
        }
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    private static void hold(LocalPlayer player, RopeEntity near, float spot) {
        rope = near;
        along = spot;
        standing = null;
        left = null;
        held = 0;
        Vec3 out = player.position().subtract(near.body.along(spot)).multiply(1, 0, 1);
        if (out.lengthSqr() > 0.01) side = out.normalize();
        // The rope takes over the speed the player came with.
        near.body.push(spot, player.getDeltaMovement().multiply(0.7, 0, 0.7));
        player.playSound(SoundEvents.WOOL_STEP, 0.8F, 0.8F);
        Network.sendHold(near.getId());
    }

    private static boolean fits(LocalPlayer player, Vec3 feet) {
        return player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(feet).deflate(0.015));
    }

    /**
     * The body hangs beside the rope, not in it: on the near side if there is room, otherwise wherever the walls leave some.
     * Null when it can't be at this height at all.
     */
    @Nullable
    private static Vec3 beside(LocalPlayer player, Vec3 feet, Vec3 look) {
        for (double out : OUT) {
            Vec3 near = feet.subtract(look.scale(out));
            if (fits(player, near)) return near;
        }
        for (double out : OUT) {
            Vec3 same = feet.add(side.scale(out));
            if (fits(player, same)) return same;
        }
        Vec3 best = null;
        double most = -9;
        for (double out : OUT) {
            for (int i = 0; i < 16; i++) {
                Vec3 way = new Vec3(Math.cos(i * Math.PI / 8), 0, Math.sin(i * Math.PI / 8));
                double like = way.dot(side) - out;
                if (like <= most || !fits(player, feet.add(way.scale(out)))) continue;
                most = like;
                best = feet.add(way.scale(out));
            }
        }
        return best;
    }

    /** Somewhere to stand next to the hook, preferably the way the player looks. */
    @Nullable
    private static Vec3 ledge(LocalPlayer player, Vec3 look) {
        Vec3 hook = rope.position();
        Vec3 best = null;
        double most = -9;
        for (int i = 0; i < 8; i++) {
            Vec3 way = new Vec3(Math.cos(i * Math.PI / 4), 0, Math.sin(i * Math.PI / 4));
            for (double out = 0.5; out < 1.1; out += 0.25) {
                double like = way.dot(look) - out;
                if (like <= most) continue;
                Vec3 at = hook.add(way.scale(out));
                for (int y = Mth.floor(hook.y + 1.3); y >= Mth.floor(hook.y - 0.7); y--) {
                    BlockPos ground = BlockPos.containing(at.x, y, at.z);
                    VoxelShape shape = player.level().getBlockState(ground).getCollisionShape(player.level(), ground);
                    if (shape.isEmpty()) continue;
                    Vec3 top = new Vec3(at.x, y + shape.max(Direction.Axis.Y), at.z);
                    if (top.y > hook.y - 0.75 && top.y < hook.y + 1.3 && fits(player, top)) {
                        most = like;
                        best = top;
                    }
                    break;
                }
            }
        }
        return best;
    }

    /** Floor to step on to from anywhere on the rope: nearly level with the feet, and in front of the player. */
    @Nullable
    private static Vec3 landing(LocalPlayer player, Vec3 look) {
        Vec3 feet = player.position();
        for (double turn : new double[] {0, 0.4, -0.4, 0.8, -0.8}) {
            Vec3 way = look.yRot((float) turn);
            for (double out = 0.6; out < 2.1; out += 0.25) {
                Vec3 at = feet.add(way.scale(out));
                for (int y = Mth.floor(feet.y + 1.3); y >= Mth.floor(feet.y - 1.2); y--) {
                    BlockPos ground = BlockPos.containing(at.x, y, at.z);
                    VoxelShape shape = player.level().getBlockState(ground).getCollisionShape(player.level(), ground);
                    if (shape.isEmpty()) continue;
                    Vec3 top = new Vec3(at.x, y + shape.max(Direction.Axis.Y), at.z);
                    if (top.y < feet.y + 1.35 && top.y > feet.y - 1.25 && fits(player, top)) return top;
                    break;
                }
            }
        }
        return null;
    }

    private static void still(Input input) {
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = false;
    }

    /** Over the edge: up first, then on to it. */
    private static void pullUp(LocalPlayer player, Input input) {
        Vec3 way = standing.subtract(player.position());
        if (--pulling <= 0 || way.length() > 3.5) {
            standing = null;
            return;
        }
        if (way.y <= 0.02 && way.horizontalDistance() < 0.12) {
            player.setDeltaMovement(Vec3.ZERO);
            standing = null;
            letGo(15);
            return;
        }
        double rise = way.y > 0.001 ? Math.min(0.2, way.y + 0.03) : 0;
        Vec3 over = new Vec3(way.x, 0, way.z);
        double far = over.length();
        // Against the edge until the feet are above it.
        over = far < 0.01 ? Vec3.ZERO : over.scale(Math.min(far, way.y > 0.1 ? 0.02 : 0.2) / far);
        player.setDeltaMovement(over.x, rise, over.z);
        player.resetFallDistance();
        still(input);
    }

    private static void climb(LocalPlayer player, Input input, boolean jumped) {
        float strength = arms(player);
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        if (input.shiftKeyDown) {
            player.setDeltaMovement(rope.body.speed(along));
            letGo(12);
            return;
        }
        if (standing != null) {
            pullUp(player, input);
            return;
        }
        held++;
        if (jumped) {
            // On to solid ground if there is some within a step or two the way they look, otherwise a proper leap.
            standing = landing(player, look);
            if (standing != null) {
                pulling = 40;
                pullUp(player, input);
                return;
            }
            Vec3 swing = rope.body.speed(along);
            letGo(12);
            player.setDeltaMovement(swing.x * 1.3 + look.x * 0.42, 0.44, swing.z * 1.3 + look.z * 0.42);
            input.jumping = false;
            return;
        }
        float before = along;
        if (input.up) along -= 0.04F + 0.1F * strength;
        if (input.down) along += 0.22F;
        along = Mth.clamp(along, HIGHEST, Math.max(0.6F, rope.body.length() - 0.1F));
        // With the feet on the floor any way but up is simply walking off.
        boolean floor = held > 6 && !player.level().noCollision(player, player.getBoundingBox().move(0, -0.12, 0));
        if (floor && (input.down || input.left || input.right)) {
            letGo(10);
            return;
        }
        if (input.up && along <= HIGHEST + 0.05F) {
            standing = ledge(player, look);
            if (standing != null) {
                pulling = 40;
                pullUp(player, input);
                return;
            }
        }
        float swing = (input.left ? 1 : 0) - (input.right ? 1 : 0);
        if (swing != 0 && along > 1) rope.body.push(along, new Vec3(look.z, 0, -look.x).scale(swing * 0.02));

        Vec3 hold = rope.body.along(along);
        Vec3 to = beside(player, hold.add(0, -HANDS, 0), look);
        if (to == null) {
            // Rock in the way: no further than where there is room.
            along = before;
            to = beside(player, rope.body.along(along).add(0, -HANDS, 0), look);
            if (to == null) to = new Vec3(player.getX(), hold.y - HANDS, player.getZ());
        }
        Vec3 way = to.subtract(player.position());
        // From the top of a ledge: first past the edge, then down.
        if (way.y < -0.3 && way.horizontalDistance() > 0.05
                && !player.level().noCollision(player, player.getBoundingBox().move(0, -0.4, 0))) way = new Vec3(way.x, 0, way.z);
        // Whoever catches on something waits for the body instead of climbing away from it.
        if (input.up && way.y > 0.5) along = before + 0.05F;
        if (way.length() > 2.8) {
            letGo(15);
            return;
        }
        Vec3 out = player.position().subtract(rope.body.along(along)).multiply(1, 0, 1);
        if (out.lengthSqr() > 0.01) side = out.normalize();
        player.setDeltaMovement(way.length() > 0.5 ? way.normalize().scale(0.5) : way);
        player.resetFallDistance();
        still(input);
        if (Math.abs(along - before) > 0.01F && ++rustle % 7 == 0) player.playSound(SoundEvents.WOOL_STEP, 0.4F, 0.9F);
    }

    /** Sneak and hold use on the hook to take the whole rope back. */
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean pressed = player != null && mc.screen == null && mc.options.keyUse.isDown();
        if (!pressed) taken = false;
        boolean holding = pressed && player.isShiftKeyDown();
        RopeEntity aimed = holding && !taken && rope == null && !PainBridge.isUnconscious(player) ? Ropes.hookAimedAt(player) : null;
        if (aimed == null) {
            taking = 0;
            return;
        }
        if (taking++ % 5 == 0) player.playSound(SoundEvents.CHAIN_STEP, 0.5F, 1.2F);
        if (taking < TAKES) return;
        taking = 0;
        taken = true;
        Network.sendTakeRope(aimed.getId());
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (rope != null && held < 100 && mc.player != null && !mc.options.hideGui && mc.screen == null) {
            int fade = Math.min(255, (100 - held) * 12);
            if (fade > 8) event.getGuiGraphics().drawCenteredString(mc.font, Component.translatable("message.injury_adaptation.rope.off", mc.options.keyJump.getTranslatedKeyMessage(),
                    mc.options.keyShift.getTranslatedKeyMessage()), event.getGuiGraphics().guiWidth() / 2, event.getGuiGraphics().guiHeight() / 2 + 24, fade << 24 | 0xFFFFFF);
        }
        if (mc.player == null || mc.options.hideGui || mc.screen != null || rope != null || !mc.player.isShiftKeyDown()) return;
        if (taking == 0 && Ropes.hookAimedAt(mc.player) == null) return;
        var graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + 12;
        if (taking == 0) {
            graphics.drawCenteredString(mc.font, Component.translatable("message.injury_adaptation.rope.take", mc.options.keyUse.getTranslatedKeyMessage()), x, y, 0xB0FFFFFF);
            return;
        }
        graphics.fill(x - 16, y, x + 16, y + 3, 0x80000000);
        graphics.fill(x - 15, y + 1, x - 15 + 30 * taking / TAKES, y + 2, 0xE0FFFFFF);
    }

    private static void letGo(int ticks) {
        if (rope != null) {
            Network.sendHold(-1);
            left = rope;
        }
        rope = null;
        standing = null;
        cooldown = ticks;
    }

    /** Knocked off by the server. */
    public static void slip() {
        LedgeHanging.slip();
        rope = null;
        cooldown = 45;
    }
}
