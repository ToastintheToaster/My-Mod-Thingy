package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.compat.Ragdolls;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** Sudden attacks that come with brain damage, more often the worse it is. */
public final class BrainEpisodes {
    public enum Kind {
        /** The view goes white, then comes back in big blurry pixels, with an eerie sound. */
        FLASH,
        /** The view shakes harder and harder until the body gives out. */
        COLLAPSE
    }

    private static final class State {
        int nextAllowed;
        int collapseAt = -1;
    }

    private static final float DAMAGED = 80.0F;
    private static final int REST = 20 * 25;
    /** How long the shaking lasts before the fall. Matches the client's effect. */
    public static final int SHAKE_TICKS = 50;
    private static final int LIMP_TICKS = 80;

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private BrainEpisodes() {}

    public static void tick(ServerPlayer player) {
        State state = STATES.get(player);
        if (state != null && state.collapseAt >= 0 && player.tickCount >= state.collapseAt) {
            state.collapseAt = -1;
            if (player.isAlive() && !Ragdolls.collapse(player, LIMP_TICKS)) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LIMP_TICKS, 6, false, false));
            }
        }
        if (player.tickCount % 20 != 0 || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        float brain = Wounds.health(player).map(health -> health.getBrainHealth()).orElse(100.0F);
        if (brain >= DAMAGED || PainBridge.isUnconscious(player)) return;
        if (state != null && player.tickCount < state.nextAllowed) return;
        // Every four minutes or so at first, about once a minute when it is really bad.
        double chance = (1 / 240.0 + (DAMAGED - brain) / DAMAGED / 60.0) * Config.BRAIN_EPISODE_RATE.get();
        if (player.getRandom().nextDouble() < chance) {
            start(player, player.getRandom().nextFloat() < 0.55F ? Kind.FLASH : Kind.COLLAPSE);
        }
    }

    public static void start(ServerPlayer player, Kind kind) {
        State state = STATES.computeIfAbsent(player, p -> new State());
        state.nextAllowed = player.tickCount + REST;
        if (kind == Kind.COLLAPSE) state.collapseAt = player.tickCount + SHAKE_TICKS;
        Network.sendEpisode(player, kind);
    }

    public static void forget(Player player) {
        STATES.remove(player);
    }
}
