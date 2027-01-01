package com.deeperslate.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Limbs, eyes and bones, which only Injury Adaptation (from 0.15.0) knows about. Without it everything is plain damage. */
public final class Anatomy {
    private static final int ALL_LIMBS = 15;
    private static final int OUT_COLD = 16;
    private static final MethodHandle STATE = find("state", int.class);
    private static final MethodHandle TEAR = find("tear", boolean.class, int.class, int.class);
    private static final MethodHandle BITE = find("bite", boolean.class, int.class);
    private static final MethodHandle SLAM = find("slam", boolean.class, int.class);

    private static final MethodHandle MAUL = find("maul", boolean.class);
    private static final MethodHandle HOLD = find("hold", void.class);
    private static final MethodHandle FLING = find("fling", boolean.class, Vec3.class);

    private Anatomy() {}

    private static MethodHandle find(String name, Class<?> answer, Class<?>... more) {
        if (!ModList.get().isLoaded("injury_adaptation")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.injuryadaptation.compat.Mauling"), name,
                    MethodType.methodType(answer, ServerPlayer.class, more));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static int state(LivingEntity victim) {
        if (STATE == null || !(victim instanceof ServerPlayer player)) return ALL_LIMBS;
        try {
            return (int) STATE.invoke(player);
        } catch (Throwable e) {
            return ALL_LIMBS;
        }
    }

    public static boolean isOut(LivingEntity victim) {
        return (state(victim) & OUT_COLD) != 0;
    }

    /** Left arm, right arm, left leg, right leg, one bit each. */
    public static int limbs(LivingEntity victim) {
        return state(victim) & ALL_LIMBS;
    }

    /** What happened to the body: null when nothing here could tell, so that plain damage is needed. True when this attack is over. */
    public static Boolean tear(LivingEntity victim, int limb, int stage) {
        if (TEAR == null || !(victim instanceof ServerPlayer player)) return null;
        try {
            return (boolean) TEAR.invoke(player, limb, stage);
        } catch (Throwable e) {
            return null;
        }
    }

    public static Boolean bite(LivingEntity victim, int stage) {
        if (BITE == null || !(victim instanceof ServerPlayer player)) return null;
        try {
            return (boolean) BITE.invoke(player, stage);
        } catch (Throwable e) {
            return null;
        }
    }

    public static Boolean slam(LivingEntity victim, int count) {
        if (SLAM == null || !(victim instanceof ServerPlayer player)) return null;
        try {
            return (boolean) SLAM.invoke(player, count);
        } catch (Throwable e) {
            return null;
        }
    }

    /** One random, severe injury. False when nothing here knows how, so that plain damage is needed. */
    public static boolean maul(LivingEntity victim) {
        if (MAUL == null || !(victim instanceof ServerPlayer player)) return false;
        try {
            return (boolean) MAUL.invoke(player);
        } catch (Throwable e) {
            return false;
        }
    }

    /** Keeps someone from being a ragdoll while they are held. */
    public static void hold(LivingEntity victim) {
        if (HOLD == null || !(victim instanceof ServerPlayer player)) return;
        try {
            HOLD.invoke(player);
        } catch (Throwable e) {
            // Then they stay as they are.
        }
    }

    /** Sends them flying as a ragdoll. False where there are none, so that they fly standing up. */
    public static boolean fling(LivingEntity victim, Vec3 flight) {
        if (FLING == null || !(victim instanceof ServerPlayer player)) return false;
        try {
            return (boolean) FLING.invoke(player, flight);
        } catch (Throwable e) {
            return false;
        }
    }
}
