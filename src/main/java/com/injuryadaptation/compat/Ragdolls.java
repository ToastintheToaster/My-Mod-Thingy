package com.injuryadaptation.compat;

import com.injuryadaptation.Config;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.rope.Ropes;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** Decides when a player goes limp. The ragdoll itself is done by Ragdollified Reactions. */
public final class Ragdolls {
    private static final int HIT_WINDOW = 10;
    private static final float ROLLED_OFF = 12;
    private static final int SHORT = 35;
    private static final int LONGEST = 100;
    /** Reactions refuses to start again within half a second of the last one. */
    private static final int RETRY = 12;

    private static final class State {
        float recentDamage;
        int lastHit = Integer.MIN_VALUE / 2;
        int cooldownUntil;
        int limpUntil;
        int nextTry;
        boolean ours;
        Vec3 launch = Vec3.ZERO;
        int lastLimp = Integer.MIN_VALUE / 2;
        Vec3 lastPosition;
        boolean out;
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private Ragdolls() {}

    private static boolean available() {
        return ModList.get().isLoaded("ragdollifiedreactions") && Config.RAGDOLLS.get();
    }

    /** Lets ragdolls know which limbs are gone. Called once while the game starts. */
    public static void register() {
        if (ModList.get().isLoaded("ragdollified")) LimbBridge.register();
    }

    /** Drops a cut-off arm or leg on the ground, if Ragdollified is installed. */
    public static void dropLimb(Player player, Limb limb) {
        if (ModList.get().isLoaded("ragdollified") && Config.RAGDOLLS.get()) LimbBridge.drop(player, limb);
    }

    public static void dropLeg(net.minecraft.world.entity.LivingEntity zombie, boolean right) {
        if (ModList.get().isLoaded("ragdollified") && Config.RAGDOLLS.get()) LimbBridge.dropLeg(zombie, right);
    }

    static void dropHead(Player player) {
        if (ModList.get().isLoaded("ragdollified") && Config.RAGDOLLS.get()) LimbBridge.dropHead(player);
    }

    public static void forget(Player player) {
        STATES.remove(player);
    }

    public static void onHurt(ServerPlayer player, DamageSource source, float amount) {
        if (!available() || player.isCreative() || player.isSpectator()) return;
        State state = STATES.computeIfAbsent(player, p -> new State());
        int now = player.tickCount;

        if (source.is(DamageTypeTags.IS_FALL)) {
            // Rolling off a landing keeps you on your feet, unless it was a terrible one.
            boolean rolled = amount < ROLLED_OFF && ParCoolBridge.isInControl(player);
            if (amount >= Config.RAGDOLL_FALL_DAMAGE.get() && !rolled && !wasLimp(player)) goLimp(player, state, SHORT + (int) (amount * 4), source, amount);
            return;
        }
        // Something heavy landing on you always knocks you over.
        if (source.is(DamageTypeTags.DAMAGES_HELMET)) {
            goLimp(player, state, SHORT + (int) (amount * 5), source, amount);
            state.launch = Vec3.ZERO;
            return;
        }
        float taken = source.is(DamageTypeTags.BYPASSES_ARMOR) ? amount : CombatRules.getDamageAfterAbsorb(amount,
                player.getArmorValue(), (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        if (now - state.lastHit > HIT_WINDOW) state.recentDamage = 0;
        state.lastHit = now;
        state.recentDamage += taken;
        boolean blast = source.is(DamageTypeTags.IS_EXPLOSION);
        if (state.recentDamage < Config.RAGDOLL_DAMAGE.get() || !blast && now < state.cooldownUntil) return;
        if (!blast) state.cooldownUntil = now + Config.RAGDOLL_COOLDOWN.get() * 20;
        goLimp(player, state, SHORT + (int) (state.recentDamage * 2), source, taken);
        state.recentDamage = 0;
    }

    /** Goes limp no matter the cooldown. False when ragdolls are switched off or not installed. */
    public static boolean collapse(ServerPlayer player, int ticks) {
        if (!available()) return false;
        State state = STATES.computeIfAbsent(player, p -> new State());
        state.limpUntil = Math.max(state.limpUntil, player.tickCount + ticks);
        state.launch = player.getDeltaMovement().multiply(20, 0, 20);
        return true;
    }

    /** Thrown through the air, limp. The speed is in blocks a tick. */
    static boolean fling(ServerPlayer player, Vec3 flight, int ticks) {
        if (!collapse(player, ticks)) return false;
        State state = STATES.get(player);
        state.launch = flight.scale(20);
        state.nextTry = 0;
        return true;
    }

    /** Ends whatever ragdoll there is, no matter who started it. */
    static void standUp(ServerPlayer player) {
        State state = STATES.get(player);
        if (state != null) state.limpUntil = 0;
        if (ModList.get().isLoaded("ragdollifiedreactions") && ReactionsBridge.isRagdolled(player)) ReactionsBridge.stop(player);
    }

    /** Limp now, or a moment ago. */
    public static boolean wasLimp(ServerPlayer player) {
        State state = STATES.get(player);
        return state != null && player.tickCount - state.lastLimp < 15;
    }

    /** Keeps someone who has just hit the ground lying there. */
    public static void stayDown(ServerPlayer player, int ticks) {
        State state = STATES.get(player);
        if (state != null) state.limpUntil = Math.max(state.limpUntil, player.tickCount + Math.min(LONGEST, ticks));
    }

    /** Long falls make the body tumble, so it can land on any side. */
    private static void tumble(ServerPlayer player, State state) {
        Vec3 now = player.position();
        Vec3 moved = state.lastPosition == null ? Vec3.ZERO : now.subtract(state.lastPosition);
        state.lastPosition = now;
        if (!Config.LIMB_FALLS.get() || player.fallDistance < Config.RAGDOLL_FALL_DAMAGE.get() + 3 || player.onGround() || player.isCreative()
                || player.isFallFlying() || player.isInWater() || player.getAbilities().flying || player.isPassenger()
                || player.hasEffect(MobEffects.SLOW_FALLING) || moved.y > -0.3 || moved.lengthSqr() > 25 || Ropes.isHolding(player) || ParCoolBridge.isInControl(player)) return;
        if (player.tickCount >= state.limpUntil) state.launch = moved.scale(20);
        state.limpUntil = Math.max(state.limpUntil, player.tickCount + SHORT);
    }

    private static void goLimp(ServerPlayer player, State state, int ticks, DamageSource source, float damage) {
        state.limpUntil = Math.max(state.limpUntil, player.tickCount + Math.min(LONGEST, ticks));
        Vec3 push = Vec3.ZERO;
        if (source.getSourcePosition() != null) {
            Vec3 away = player.position().subtract(source.getSourcePosition()).multiply(1, 0, 1);
            if (away.lengthSqr() > 1.0E-4) push = away.normalize().scale(Math.min(7, 2 + damage * 0.3)).add(0, 1.5, 0);
        }
        // Speeds here are per second, the player's own is per tick.
        state.launch = player.getDeltaMovement().multiply(20, 0, 20).add(push);
    }

    public static void tick(ServerPlayer player) {
        if (!available()) return;
        State state = STATES.get(player);
        boolean unconscious = player.isAlive() && !player.isCreative() && PainBridge.isUnconscious(player);
        if (state == null) {
            if (!unconscious && player.fallDistance < 1) return;
            state = new State();
            STATES.put(player, state);
        }
        // Hovering at the edge of consciousness would throw them down again every second.
        state.out = unconscious || state.out && player.isAlive() && !player.isCreative() && PainBridge.isDrowsy(player);
        boolean limp = ReactionsBridge.isRagdolled(player);
        if (limp) state.lastLimp = player.tickCount;
        tumble(player, state);
        // Conscious and pressed the get-up key: let them.
        if (state.ours && !limp && !unconscious) {
            state.out = false;
            state.ours = false;
            state.limpUntil = 0;
        }
        boolean wanted = player.isAlive() && !player.isSpectator() && !player.isPassenger() && (state.out || player.tickCount < state.limpUntil);
        if (wanted && !limp && player.tickCount >= state.nextTry && !player.isSleeping()) {
            ReactionsBridge.start(player, state.launch);
            state.launch = Vec3.ZERO;
            state.ours = ReactionsBridge.isRagdolled(player);
            state.nextTry = player.tickCount + (state.ours ? RETRY : 40);
        } else if (!wanted && limp && state.ours) {
            ReactionsBridge.stop(player);
            state.ours = false;
            state.nextTry = player.tickCount + RETRY;
        } else if (!limp) {
            state.ours = false;
        }
    }
}
