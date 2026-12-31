package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.compat.Ragdolls;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Sudden attacks that come with brain damage, more often the worse it is. */
public final class BrainEpisodes {
    public enum Kind {
        /** The view goes white, then comes back in big blurry pixels, with an eerie sound. */
        FLASH,
        /** The view shakes harder and harder until the body gives out. */
        COLLAPSE,
        /** The things the player carries trade places. */
        SCRAMBLE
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
            float roll = player.getRandom().nextFloat();
            start(player, roll < 0.4F ? Kind.FLASH : roll < 0.7F ? Kind.COLLAPSE : Kind.SCRAMBLE);
        }
    }

    public static void start(ServerPlayer player, Kind kind) {
        State state = STATES.computeIfAbsent(player, p -> new State());
        state.nextAllowed = player.tickCount + REST;
        if (kind == Kind.COLLAPSE) state.collapseAt = player.tickCount + SHAKE_TICKS;
        if (kind == Kind.SCRAMBLE) scramble(player);
        Network.sendEpisode(player, kind);
    }

    /** Armor and the offhand stay where they are. */
    private static void scramble(ServerPlayer player) {
        player.stopUsingItem();
        List<ItemStack> items = player.getInventory().items;
        for (int i = items.size() - 1; i > 0; i--) Collections.swap(items, i, player.getRandom().nextInt(i + 1));
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    public static void forget(Player player) {
        STATES.remove(player);
    }
}
