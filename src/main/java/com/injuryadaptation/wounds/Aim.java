package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.rope.ThrownRope;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Hurt arms and hands shake. Counts for guns, bows, crossbows and everything thrown. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID)
public final class Aim {
    /** Degrees off, most of the time, with arms that are good for nothing. */
    private static final double WORST = 11;

    /** Pellets of one shot go wrong together, on top of their own spread. */
    private record Miss(int tick, double side, double up) {}

    private static final Map<Player, Miss> LAST = new WeakHashMap<>();

    private Aim() {}

    /** 0 is steady, 1 is hopeless. The working arm counts a little more. */
    public static double shaking(Player player) {
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        double main = Math.min(PainBridge.condition(player, right ? Limb.RIGHT_ARM : Limb.LEFT_ARM), PainBridge.condition(player, right ? Limb.RIGHT_HAND : Limb.LEFT_HAND));
        double other = Math.min(PainBridge.condition(player, right ? Limb.LEFT_ARM : Limb.RIGHT_ARM), PainBridge.condition(player, right ? Limb.LEFT_HAND : Limb.RIGHT_HAND));
        return Mth.clamp(1 - main * 0.6 - other * 0.4, 0, 1);
    }

    // After everything else that changes how it flies, before anyone is told about it.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof ServerPlayer player)
                || shot.tickCount > 0 || shot instanceof ThrownRope || shot instanceof FishingHook || shot instanceof ThrownEnderpearl || player.isCreative()) return;
        double degrees = WORST * Config.UNSTEADY_AIM.get() * Math.pow(shaking(player), 1.2);
        Vec3 way = shot.getDeltaMovement();
        if (degrees < 0.1 || way.lengthSqr() < 1.0E-4) return;
        Miss miss = LAST.get(player);
        if (miss == null || miss.tick != player.tickCount) {
            RandomSource random = player.getRandom();
            miss = new Miss(player.tickCount, Mth.clamp(random.nextGaussian(), -2, 2), Mth.clamp(random.nextGaussian(), -2, 2));
            LAST.put(player, miss);
        }
        double off = Math.tan(Math.toRadians(degrees)) * way.length();
        Vec3 side = Math.abs(way.y) > way.length() * 0.99 ? new Vec3(1, 0, 0) : way.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(way).normalize();
        Vec3 now = way.add(side.scale(miss.side * off)).add(up.scale(miss.up * off)).normalize().scale(way.length());
        shot.setDeltaMovement(now);
        shot.setYRot((float) Math.toDegrees(Mth.atan2(now.x, now.z)));
        shot.setXRot((float) Math.toDegrees(Mth.atan2(now.y, now.horizontalDistance())));
        shot.yRotO = shot.getYRot();
        shot.xRotO = shot.getXRot();
    }
}
