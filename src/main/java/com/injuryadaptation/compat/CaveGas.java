package com.injuryadaptation.compat;

import com.injuryadaptation.burnt.BurntSmoke;
import com.injuryadaptation.wounds.Wounds;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

/** The Deeperslate mod's cave gas: no breathing, a burning chest, a pounding head and damaged lungs. A mask helps. */
public final class CaveGas {
    private static final MethodHandle IN_GAS = find();
    private static final float CHEST_PAIN = 55;
    private static final float HEAD_PAIN = 40;
    private static final float PAIN_GAIN = 5;
    private static final float MUSCLE_LOSS = 0.6F;
    private static final float SKIN_LOSS = 0.25F;

    private CaveGas() {}

    private static MethodHandle find() {
        if (!ModList.get().isLoaded("deeperslate")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.deeperslate.hazard.Gas"), "isBreathing",
                    MethodType.methodType(boolean.class, Entity.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public static boolean surrounds(ServerPlayer player) {
        if (IN_GAS == null) return false;
        try {
            return (boolean) IN_GAS.invoke((Entity) player);
        } catch (Throwable e) {
            return false;
        }
    }

    /** Twice a second, after {@link BurntSmoke#update} has worked out who can't breathe. */
    public static void update(ServerPlayer player) {
        if (!BurntSmoke.isChoking(player) || !surrounds(player)) return;
        Wounds.health(player).ifPresent(health -> {
            hurt(health, Limb.CHEST, CHEST_PAIN);
            hurt(health, Limb.HEAD, HEAD_PAIN);
            health.setLimbMuscleHealth(Limb.CHEST, Math.max(0, health.getLimbMuscleHealth(Limb.CHEST) - MUSCLE_LOSS));
            health.setLimbSkinHealth(Limb.CHEST, Math.max(0, health.getLimbSkinHealth(Limb.CHEST) - SKIN_LOSS));
        });
    }

    private static void hurt(PlayerHealthData health, Limb limb, float most) {
        float pain = health.getLimbPain(limb);
        if (pain < most) health.setLimbPain(limb, Math.min(most, pain + PAIN_GAIN));
    }
}
