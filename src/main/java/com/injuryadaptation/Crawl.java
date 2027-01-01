package com.injuryadaptation;

import com.injuryadaptation.rope.Ropes;
import net.minecraft.world.entity.player.Player;

/** Down on hands and knees, for as long as the player wants. */
public final class Crawl {
    /** Implemented on Player. */
    public interface Holder {
        boolean injuryAdaptation$crawls();

        void injuryAdaptation$setCrawls(boolean crawls);
    }

    private Crawl() {}

    public static boolean wants(Player player) {
        return ((Holder) player).injuryAdaptation$crawls();
    }

    public static void set(Player player, boolean crawls) {
        ((Holder) player).injuryAdaptation$setCrawls(crawls);
    }

    public static boolean isPossible(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping() && !player.getAbilities().flying
                && !player.isFallFlying() && !player.isInWater() && !player.isAutoSpinAttack() && !Ropes.isHolding(player);
    }

    public static boolean isCrawling(Player player) {
        return wants(player) && isPossible(player);
    }
}
