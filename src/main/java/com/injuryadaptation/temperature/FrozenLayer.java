package com.injuryadaptation.temperature;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/** The third cave layer of the Deeperslate mod, when it is installed. */
public final class FrozenLayer {
    private static final float COLD = 18.0F;
    private static final MethodHandle CHILL = find();

    private FrozenLayer() {}

    private static MethodHandle find() {
        if (!ModList.get().isLoaded("deeperslate")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.deeperslate.world.Depths"), "chill",
                    MethodType.methodType(float.class, Entity.class));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** Prototype: Pain makes it hotter the deeper you go; here the cold takes over instead. */
    public static float cool(Player player, float ambient) {
        if (CHILL == null) return ambient;
        try {
            float chill = (float) CHILL.invoke((Entity) player);
            return chill <= 0 ? ambient : Math.min(ambient, Mth.lerp(chill, ambient, COLD));
        } catch (Throwable e) {
            return ambient;
        }
    }
}
