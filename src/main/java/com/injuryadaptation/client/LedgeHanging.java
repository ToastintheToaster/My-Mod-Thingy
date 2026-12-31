package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.client.sound.SoundConfig;
import com.injuryadaptation.compat.ParCoolBridge;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hold use in the air next to a ledge to hang on to it. Left and right move along it, jump goes up and over, letting go of use drops. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class LedgeHanging {
    /** From the feet to the edge the hands hold. */
    private static final double HANG = 1.75;
    private static final double LOWEST = 1.3;
    private static final double HIGHEST = 2.3;
    /** Enough to rise a little more than two blocks. */
    private static final double JUMP = 0.58;
    private static final float PACE = 0.085F;
    /** Looking further down than this with a block in hand means building, not climbing. */
    private static final float BUILDING = 35;

    private static final Set<Integer> OTHERS = new HashSet<>();
    private static Direction wall;
    private static double edge;
    private static int cooldown;
    private static boolean jumpHeld;
    /** Ticks left to get over the edge after jumping up from it. */
    private static int vaulting;
    private static double shuffled;

    private LedgeHanging() {}

    public static boolean isHanging() {
        return wall != null;
    }

    public static boolean isHanging(AbstractClientPlayer player) {
        return player instanceof LocalPlayer ? wall != null : OTHERS.contains(player.getId());
    }

    public static void setOther(int entityId, boolean hanging) {
        if (hanging) OTHERS.add(entityId);
        else OTHERS.remove(entityId);
    }

    /** Hands full: no using or placing things while hanging. */
    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || wall == null) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();
        if (cooldown > 0) cooldown--;
        boolean jumped = input.jumping && !jumpHeld;
        jumpHeld = input.jumping;
        if (vaulting > 0) goOver(player);
        if (wall == null) {
            if (canStart(player, input)) grab(player);
            if (wall == null) return;
            jumped = false;
        }
        boolean held = Minecraft.getInstance().options.keyUse.isDown();
        if (!held || input.shiftKeyDown || !RopeClimbing.canHold(player) || player.onGround() && input.down) {
            letGo(8);
            return;
        }
        hang(player, input, jumped);
    }

    private static boolean canStart(LocalPlayer player, Input input) {
        Minecraft mc = Minecraft.getInstance();
        if (!SoundConfig.LEDGES.get() || cooldown > 0 || vaulting > 0 || mc.screen != null || !mc.options.keyUse.isDown()
                || player.onGround() || input.shiftKeyDown || player.isUsingItem() || player.onClimbable() || RopeClimbing.isClimbing()
                || player.getDeltaMovement().y > 0.3 || !RopeClimbing.canHold(player)) return false;
        if (player.getMainHandItem().getItem() instanceof BlockItem && player.getXRot() > BUILDING) return false;
        // Whatever ParCool has already started goes first.
        return !ParCoolBridge.isInControl(player);
    }

    private static void grab(LocalPlayer player) {
        Direction ahead = Direction.fromYRot(player.getYRot());
        double fall = Mth.clamp(-player.getDeltaMovement().y, 0, 1);
        double top = top(player, player.position(), ahead, LOWEST, HIGHEST + fall);
        if (Double.isNaN(top) || !player.level().noCollision(player, player.getBoundingBox().move(0, top - HANG - player.getY(), 0))) return;
        wall = ahead;
        edge = top;
        player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.7F, 0.8F);
        Network.sendHang(true);
    }

    /** The height of an edge in front of someone standing there, with room above it for the hands, or not a number. */
    private static double top(LocalPlayer player, Vec3 at, Direction way, double lowest, double highest) {
        double x = at.x + way.getStepX() * 0.5;
        double z = at.z + way.getStepZ() * 0.5;
        for (int y = Mth.floor(at.y + lowest) - 1; y <= Mth.floor(at.y + highest); y++) {
            BlockPos pos = BlockPos.containing(x, y, z);
            VoxelShape shape = player.level().getBlockState(pos).getCollisionShape(player.level(), pos, CollisionContext.of(player));
            double top = Double.NEGATIVE_INFINITY;
            for (AABB box : shape.toAabbs()) {
                AABB part = box.move(pos);
                if (part.minX <= x && part.maxX >= x && part.minZ <= z && part.maxZ >= z) top = Math.max(top, part.maxY);
            }
            if (top < at.y + lowest || top > at.y + highest) continue;
            if (player.level().noCollision(player, new AABB(x - 0.1, top + 0.01, z - 0.1, x + 0.1, top + 0.35, z + 0.1))) return top;
        }
        return Double.NaN;
    }

    private static void hang(LocalPlayer player, Input input, boolean jumped) {
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 towards = new Vec3(wall.getStepX(), 0, wall.getStepZ());
        double facing = look.dot(towards);
        double now = top(player, player.position(), wall, LOWEST - 0.4, HIGHEST + 0.8);
        if (Double.isNaN(now) || Math.abs(now - edge) > 0.65) {
            letGo(8);
            return;
        }
        edge = now;
        if (jumped) {
            boolean away = facing < -0.2;
            Vec3 speed = away ? new Vec3(look.x * 0.36, 0.44, look.z * 0.36) : new Vec3(0, JUMP, 0);
            player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.8F, 1.1F);
            letGo(10);
            player.setDeltaMovement(speed);
            if (!away) {
                over = towards;
                vaulting = 16;
            }
            input.jumping = false;
            return;
        }
        // Along the wall, whichever way that is on the screen.
        Vec3 move = Vec3.ZERO;
        int side = (input.left ? 1 : 0) - (input.right ? 1 : 0);
        if (side != 0) {
            Vec3 left = new Vec3(look.z, 0, -look.x).scale(side);
            Vec3 along = new Vec3(Math.abs(towards.z), 0, Math.abs(towards.x));
            along = along.scale(Math.signum(left.dot(along)));
            float arms = RopeClimbing.arms(player);
            Vec3 step = along.scale(PACE * (0.4F + 0.6F * arms));
            // The hands go first, so look a little further.
            double next = top(player, player.position().add(along.scale(0.22)), wall, LOWEST - 0.4, HIGHEST + 0.8);
            if (!Double.isNaN(next) && Math.abs(next - edge) <= 0.6) move = step;
            shuffled += move.length();
            if (shuffled > 0.55) {
                shuffled = 0;
                player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.35F, 0.9F);
            }
        }
        player.setDeltaMovement(move.x + towards.x * 0.06, Mth.clamp(edge - HANG - player.getY(), -0.3, 0.3), move.z + towards.z * 0.06);
        player.resetFallDistance();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = false;
    }

    private static Vec3 over = Vec3.ZERO;

    /** Jumping up alone would only come down in front of the wall again. */
    private static void goOver(LocalPlayer player) {
        if (player.onGround() || player.getY() < edge - 1.9) {
            vaulting = player.onGround() ? 0 : vaulting - 1;
            return;
        }
        vaulting--;
        if (player.getY() < edge || Minecraft.getInstance().options.keyDown.isDown()) return;
        Vec3 speed = player.getDeltaMovement();
        player.setDeltaMovement(over.x * 0.2 + speed.x * 0.3, speed.y, over.z * 0.2 + speed.z * 0.3);
    }

    private static void letGo(int ticks) {
        if (wall != null) Network.sendHang(false);
        wall = null;
        cooldown = ticks;
    }

    /** Knocked off by the server. */
    static void slip() {
        wall = null;
        vaulting = 0;
        cooldown = 45;
    }

    static void clear() {
        wall = null;
        vaulting = 0;
        OTHERS.clear();
    }
}
