package com.injuryadaptation.compat;

import com.injuryadaptation.InjuryAdaptation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.apache.logging.log4j.LogManager;

/**
 * Asks ParCool whether a player is in control of a jump or fall. Versions 3 and 4 are built differently
 * inside, so this goes by names, and simply says no when it doesn't find them.
 */
final class ParCoolBridge {
    /** Goes on in the air after running off an edge, which isn't control. */
    private static final Set<String> RUNNING = Set.of("FastRun", "SuperSprint", "ChargeJump", "Castaway");
    private static final Method FIND;
    private static final Method LIST;
    private static Method isDoing;
    private static Field rollKey;
    private static boolean lookedForRoll;

    static {
        Method find = null;
        Method list = null;
        if (ModList.get().isLoaded("parcool")) {
            for (String name : new String[] {"com.alrex.parcool.common.Parkourability", "com.alrex.parcool.common.capability.Parkourability"}) {
                try {
                    Class<?> type = Class.forName(name);
                    find = type.getMethod("get", Player.class);
                    for (Method method : type.getMethods()) {
                        if (method.getParameterCount() == 0 && (method.getName().equals("getActions") || method.getName().equals("getList"))) list = method;
                    }
                    break;
                } catch (ReflectiveOperationException | LinkageError e) {
                    // The other version, then.
                }
            }
            if (list == null) LogManager.getLogger(InjuryAdaptation.MOD_ID).warn("This ParCool version is unknown; long falls may interrupt its moves");
        }
        FIND = find;
        LIST = list;
    }

    private ParCoolBridge() {}

    static boolean isInControl(Player player) {
        if (LIST == null) return false;
        try {
            Object parkour = FIND.invoke(null, player);
            if (parkour == null) return false;
            for (Object action : (Iterable<?>) LIST.invoke(parkour)) {
                String name = action.getClass().getSimpleName();
                if (name.equals("Breakfall") && holdsRoll(action)) return true;
                if (RUNNING.contains(name)) continue;
                if (isDoing == null) isDoing = find(action.getClass(), "isDoing");
                if (isDoing != null && (boolean) isDoing.invoke(action)) return true;
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
        return false;
    }

    private static Method find(Class<?> type, String name) {
        for (Method method : type.getMethods()) if (method.getName().equals(name) && method.getParameterCount() == 0) return method;
        return null;
    }

    /** Version 4 only starts the roll on the ground, so look at whether its key is held. */
    private static boolean holdsRoll(Object breakfall) throws ReflectiveOperationException {
        if (!lookedForRoll) {
            lookedForRoll = true;
            try {
                rollKey = breakfall.getClass().getDeclaredField("propertyInputBreakfallType");
                rollKey.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                rollKey = null;
            }
        }
        if (rollKey == null) return false;
        Object property = rollKey.get(breakfall);
        Object value = property.getClass().getMethod("get").invoke(property);
        return value != null && !value.toString().equals("NONE");
    }
}
