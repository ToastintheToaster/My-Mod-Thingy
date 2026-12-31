package com.injuryadaptation.compat;

import com.injuryadaptation.InjuryAdaptation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.apache.logging.log4j.LogManager;

/**
 * Asks ParCool whether a player is in control of a jump or fall. Versions 3 and 4 are built differently
 * inside, so this goes by names, and simply says no when it doesn't find them.
 */
public final class ParCoolBridge {
    /** Goes on in the air after running off an edge, which isn't control. */
    private static final Set<String> RUNNING = Set.of("FastRun", "SuperSprint", "ChargeJump", "Castaway");
    private static final Method FIND;
    private static final Method LIST;
    private static final Map<Class<?>, Optional<Method>> IS_DOING = new ConcurrentHashMap<>();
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

    public static boolean isInControl(Player player) {
        if (LIST == null) return false;
        try {
            Object parkour = FIND.invoke(null, player);
            if (parkour == null) return false;
            for (Object action : (Iterable<?>) LIST.invoke(parkour)) {
                String name = action.getClass().getSimpleName();
                if (name.equals("Breakfall") && holdsRoll(action) && mayRoll(parkour, action)) return true;
                if (RUNNING.contains(name)) continue;
                // In version 4, moves that are over at once don't have this.
                Optional<Method> isDoing = IS_DOING.computeIfAbsent(action.getClass(), ParCoolBridge::isDoing);
                if (isDoing.isPresent() && (boolean) isDoing.get().invoke(action)) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
        return false;
    }

    private static Optional<Method> isDoing(Class<?> type) {
        try {
            return Optional.of(type.getMethod("isDoing"));
        } catch (NoSuchMethodException e) {
            return Optional.empty();
        }
    }

    /** Version 4 has a skill tree; the key does nothing before the roll is learned. */
    private static boolean mayRoll(Object parkour, Object breakfall) throws ReflectiveOperationException {
        Object entry = breakfall.getClass().getMethod("getEntry").invoke(breakfall);
        for (Method method : parkour.getClass().getMethods()) {
            if (method.getName().equals("permit") && method.getParameterCount() == 1) return (boolean) method.invoke(parkour, entry);
        }
        return true;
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
