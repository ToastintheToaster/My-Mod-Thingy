package com.injuryadaptation.mind;

import com.injuryadaptation.wounds.Wounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A rush when something hurts or explodes out of nowhere. It keeps people on their feet. */
@Mod.EventBusSubscriber(modid = com.injuryadaptation.InjuryAdaptation.MOD_ID)
public final class Adrenaline {
    /** Without a fight for this long, the next hit is a surprise. */
    private static final int OFF_GUARD = 20 * 12;
    private static final double FELT_WITHIN = 20;
    /** Below this it doesn't help against passing out. */
    private static final float HELPS_FROM = 15;

    private static final class State {
        int lastFight = Integer.MIN_VALUE / 2;
        boolean knockedOutByBlast;
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private Adrenaline() {}

    private static State state(Player player) {
        return STATES.computeIfAbsent(player, p -> new State());
    }

    public static void forget(Player player) {
        STATES.remove(player);
    }

    public static void onHurt(ServerPlayer player, DamageSource source, float amount) {
        if (player.isCreative() || amount < 1 || source.is(DamageTypeTags.BYPASSES_ARMOR) && source.getEntity() == null) return;
        State state = state(player);
        boolean surprise = player.tickCount - state.lastFight > OFF_GUARD;
        if (source.getEntity() != null || surprise) state.lastFight = player.tickCount;
        Wounds.health(player).ifPresent(health -> {
            if (surprise) rush(health, 55 + amount * 4);
            Fear.startle(health, Math.min(25, amount * (surprise ? 3 : 1.5F)));
        });
    }

    private static void rush(PlayerHealthData health, float strength) {
        health.setAdrenaline(Math.max(health.getAdrenaline(), Math.min(120, strength)));
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity) state(player).lastFight = player.tickCount;
    }

    /** After Prototype: Pain has dazed everyone nearby. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        Explosion explosion = event.getExplosion();
        if (event.getLevel().isClientSide()) return;
        for (Player near : event.getLevel().players()) {
            if (!(near instanceof ServerPlayer player) || player.isCreative() || player.isSpectator() || !player.isAlive()) continue;
            double distance = Math.sqrt(player.distanceToSqr(explosion.getPosition()));
            // Your own TNT is no surprise.
            if (distance > FELT_WITHIN || explosion.getIndirectSourceEntity() == player) continue;
            Wounds.health(player).ifPresent(health -> {
                if (health.getContiousness() <= PASSED_OUT) {
                    ((Mind) health).injuryAdaptation$knockOut();
                    state(player).knockedOutByBlast = true;
                } else {
                    rush(health, 100 - (float) distance * 2);
                }
                Fear.startle(health, 40 * (float) (1 - distance / FELT_WITHIN));
            });
        }
    }

    public static final float PASSED_OUT = 10;

    /** Every tick: coming round after a blast is anything but slow. */
    public static void tick(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null || !state.knockedOutByBlast) return;
        Wounds.health(player).ifPresent(health -> {
            if (health.getContiousness() <= PASSED_OUT) return;
            state.knockedOutByBlast = false;
            if (player.isAlive()) rush(health, 120);
        });
    }

    /** The least consciousness adrenaline holds on to, or 0 when it can't. */
    public static float holdsOn(PlayerHealthData health) {
        float adrenaline = health.getAdrenaline();
        if (adrenaline < HELPS_FROM || health.getOxygen() < 12 || health.getBrainHealth() < 30) return 0;
        // A body in full shock needs a lot of it.
        if (health.getShock() > 0.66F && adrenaline < 60) return 0;
        return PASSED_OUT + 3 + Math.min(100, adrenaline) * 0.2F;
    }
}
