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
    private static final MethodHandle CHILL = find("chill");
    /** Both only from Deeperslate 0.5.0 on. */
    private static final MethodHandle STORM = find("storm");
    private static final MethodHandle DREAD = find("dread");
    /** Degrees a minute that the worst blizzard takes from an unprotected body. */
    private static final float STORM_COLD = 4.5F;
    private static final float COLDEST_BODY = 24.0F;

    private FrozenLayer() {}

    private static MethodHandle find(String name) {
        if (!ModList.get().isLoaded("deeperslate")) return null;
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("com.deeperslate.world.Depths"), name,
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

    private static float ask(MethodHandle question, Entity entity) {
        if (question == null) return 0;
        try {
            return (float) question.invoke(entity);
        } catch (Throwable e) {
            return 0;
        }
    }

    public static boolean isDeep(Player player) {
        return ask(CHILL, player) > 0;
    }

    /** How hard a blizzard blows on something, 0 to 1. Server side. */
    public static float storm(Entity entity) {
        return ask(STORM, entity);
    }

    public static float dread(Player player) {
        return ask(DREAD, player);
    }

    /** Body temperature after another tick in the wind. Clothes slow it down, a fire nearby stops it. */
    public static float blizzard(Player player, float body, float insulation) {
        if (player.isCreative() || player.isSpectator() || body <= COLDEST_BODY) return body;
        float storm = ask(STORM, player);
        if (storm <= 0.3F || HeatSources.warmth(player) >= 5) return body;
        float kept = Mth.clamp(insulation * 0.05F, 0, 0.75F);
        return Math.max(COLDEST_BODY, body - STORM_COLD / 1200 * storm * (1 - kept));
    }
}
