package com.injuryadaptation.rope;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Who hangs on to a ledge. Server side; the player's own game moves them. */
public final class Ledges {
    private static final Set<Player> HANGING = Collections.newSetFromMap(new WeakHashMap<>());

    private Ledges() {}

    public static boolean isHanging(Player player) {
        return HANGING.contains(player);
    }

    public static void set(ServerPlayer player, boolean hanging) {
        boolean now = hanging && player.isAlive() && !player.isSpectator() && isAtWall(player);
        if (now == HANGING.contains(player)) return;
        if (now) HANGING.add(player);
        else HANGING.remove(player);
        Network.sendHanging(player, now);
    }

    /** Nobody hangs on to thin air. */
    private static boolean isAtWall(Player player) {
        return !player.level().noCollision(player, player.getBoundingBox().inflate(0.5, 0.3, 0.5));
    }

    public static void tick(ServerPlayer player) {
        if (!HANGING.contains(player)) return;
        if (!player.isAlive() || PainBridge.isUnconscious(player) || !isAtWall(player)) {
            set(player, false);
            return;
        }
        player.resetFallDistance();
    }

    static void drop(ServerPlayer player) {
        set(player, false);
    }
}
