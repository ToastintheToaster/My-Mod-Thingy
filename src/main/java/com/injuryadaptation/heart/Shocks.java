package com.injuryadaptation.heart;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.wounds.Wounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Defibrillators that are charging. The server decides when they go off. */
public final class Shocks {
    public static final int CHARGE_TICKS = 100;
    /** CLEARED: beats normally again. The others start over: too little blood, or the body is too cold or too hot. */
    public enum Result { CLEARED, RESTARTED, COLD, HOT }

    private record Charging(Player target, InteractionHand hand, long since) {}

    private static final Map<Player, Charging> CHARGING = new WeakHashMap<>();

    private Shocks() {}

    public static void start(ServerPlayer user, Player target, InteractionHand hand) {
        Charging charging = new Charging(target, hand, user.level().getGameTime());
        if (isAllowed(user, charging)) CHARGING.put(user, charging);
    }

    public static void stop(Player user) {
        CHARGING.remove(user);
    }

    private static boolean isAllowed(ServerPlayer user, Charging charging) {
        ItemStack stack = user.getItemInHand(charging.hand);
        return stack.getItem() instanceof DefibrillatorItem && DefibrillatorItem.charges(stack) > 0
                && user.isAlive() && !user.isSpectator() && !PainBridge.isUnconscious(user)
                && charging.target.isAlive() && charging.target.level() == user.level() && charging.target.distanceToSqr(user) <= 16
                && Wounds.health(charging.target).map(health -> Heart.fibrillation(health) > 0).orElse(false);
    }

    public static void tick(ServerPlayer user) {
        Charging charging = CHARGING.get(user);
        if (charging == null) return;
        if (!isAllowed(user, charging)) {
            CHARGING.remove(user);
            return;
        }
        long time = user.level().getGameTime() - charging.since;
        Player target = charging.target;
        if (time < CHARGE_TICKS) {
            // A rising whine.
            if (time % 8 == 0) {
                user.level().playSound(null, target.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS,
                        0.35F, 0.6F + 1.3F * time / CHARGE_TICKS);
            }
            return;
        }
        CHARGING.remove(user);
        Wounds.health(target).ifPresent(health -> shock(user, target, health, user.getItemInHand(charging.hand)));
    }

    private static void shock(ServerPlayer user, Player target, PlayerHealthData health, ItemStack stack) {
        if (!user.getAbilities().instabuild) DefibrillatorItem.drain(stack);
        if (Heart.hasStopped(health)) ((Heart.Holder) health).injuryAdaptation$setStrain(1);
        Heart.setFibrillation(health, 0);
        // Enough air for the first beats, or it would stop again at once.
        health.setOxygen(Math.max(health.getOxygen(), 30));
        health.setLimbPain(Limb.CHEST, Math.min(200, health.getLimbPain(Limb.CHEST) + 15));
        if (target.onGround()) target.push(0, 0.22, 0);
        target.hurtMarked = true;
        user.serverLevel().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.35F, 1.9F);
        user.serverLevel().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, 0.6F);
        user.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                14, 0.25, 0.2, 0.25, 0.3);
        Network.sendShocked(user, target, Heart.lacksBlood(health) ? Result.RESTARTED
                : Heart.isTooCold(health) ? Result.COLD : Heart.isTooHot(health) ? Result.HOT : Result.CLEARED);
    }
}
