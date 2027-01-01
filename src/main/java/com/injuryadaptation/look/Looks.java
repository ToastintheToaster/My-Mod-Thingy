package com.injuryadaptation.look;

import com.injuryadaptation.Config;
import com.injuryadaptation.Network;
import com.injuryadaptation.Registry;
import com.injuryadaptation.compat.Mauling;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.wounds.Wounds;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Keeps track of how injured players look, drips their blood and tells everyone who can see them. Server side. */
public final class Looks {
    /** Bandages wear off after eight minutes, and fade during the last one. */
    private static final int BANDAGE_LASTS = 20 * 60 * 8;
    private static final int BANDAGE_FADES = 20 * 60;
    private static final int EVERY = 10;
    /** Bleeding is stored in litres a tick. */
    private static final float PER_MINUTE = 1200;
    private static final String TAG = "InjuryAdaptationBandages";

    private static final class State {
        final float[] blood = new float[Limb.values().length];
        final int[] bandage = new int[Limb.values().length];
        final boolean[] dirty = new boolean[Limb.values().length];
        byte[] sent = new byte[Look.SIZE];
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    private Looks() {}

    private static State state(Player player) {
        return STATES.computeIfAbsent(player, p -> {
            State state = new State();
            // Bandages last through leaving the game.
            CompoundTag saved = p.getPersistentData().getCompound(TAG);
            for (Limb limb : Limb.values()) {
                state.bandage[limb.ordinal()] = saved.getInt(limb.name());
                state.dirty[limb.ordinal()] = saved.getBoolean(limb.name() + "Rag");
            }
            return state;
        });
    }

    public static void bandage(Player player, Limb limb, boolean rag) {
        if (player.level().isClientSide || limb == null) return;
        State state = state(player);
        state.bandage[limb.ordinal()] = BANDAGE_LASTS;
        state.dirty[limb.ordinal()] = rag;
        state.blood[limb.ordinal()] *= 0.4F;
    }

    public static void forget(Player player) {
        STATES.remove(player);
    }

    public static void reset(ServerPlayer player) {
        STATES.remove(player);
        player.getPersistentData().remove(TAG);
        Network.sendLook(player, new Look(new byte[Look.SIZE]));
    }

    public static void tick(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        State state = state(player);
        drip(player, health, state);
        if (player.tickCount % EVERY != 0) return;

        boolean washed = player.isInWaterRainOrBubble();
        byte[] now = new byte[Look.SIZE];
        CompoundTag saved = new CompoundTag();
        for (Limb limb : Limb.values()) {
            int i = limb.ordinal();
            if (state.bandage[i] > 0) state.bandage[i] -= EVERY;
            boolean flesh = !health.isAmputated(limb) && Prosthetics.covering(player, limb).isEmpty();
            float bleeding = health.getLimbBleedRate(limb) * PER_MINUTE;
            float soaks = Math.min(0.12F, bleeding * 0.06F) * (state.bandage[i] > 0 ? 0.35F : 1);
            float dries = washed ? 0.03F : bleeding > 0.02F ? 0 : 0.0016F;
            state.blood[i] = Mth.clamp(state.blood[i] + soaks - dries, 0, 1);
            // It runs down to whatever is below.
            Limb below = below(limb);
            if (below != null && bleeding > 0.1F) state.blood[below.ordinal()] = Math.max(state.blood[below.ordinal()], state.blood[i] * 0.6F);
            if (!flesh) {
                state.bandage[i] = 0;
                continue;
            }
            if (state.bandage[i] > 0) {
                saved.putInt(limb.name(), state.bandage[i]);
                saved.putBoolean(limb.name() + "Rag", state.dirty[i]);
            }
            wounds(now, limb, health, state);
            put(now, limb, state.dirty[i] ? Look.Sign.DIRTY_BANDAGE : Look.Sign.BANDAGE, state.bandage[i] / (float) BANDAGE_FADES);
        }
        Look.setRaw(now, raw(player, health));
        player.getPersistentData().put(TAG, saved);
        // Again now and then, for those who only just got here.
        if (Arrays.equals(now, state.sent) && (player.tickCount % 200 != 0 || new Look(now).isClean())) return;
        state.sent = now;
        Network.sendLook(player, new Look(now));
    }

    private static void wounds(byte[] into, Limb limb, PlayerHealthData health, State state) {
        put(into, limb, Look.Sign.WOUND, (92 - health.getLimbSkinHealth(limb)) / 80);
        put(into, limb, Look.Sign.BRUISE, (85 - health.getLimbMuscleHealth(limb)) / 75);
        put(into, limb, Look.Sign.BLOOD, state.blood[limb.ordinal()]);
        put(into, limb, Look.Sign.BURN, Wounds.burn(health, limb) / 100);
        put(into, limb, Look.Sign.FROST, Wounds.frostbite(health, limb) / 100);
    }

    /** With whatever killed them. Their body keeps looking like this. */
    public static Look atDeath(ServerPlayer player, PlayerHealthData health) {
        State state = state(player);
        byte[] now = state.sent.clone();
        for (Limb limb : Limb.values()) {
            float bleeding = health.getLimbBleedRate(limb) * PER_MINUTE;
            if (bleeding > 0.05F) state.blood[limb.ordinal()] = Math.max(state.blood[limb.ordinal()], Math.min(1, 0.3F + bleeding * 0.4F));
            if (!health.isAmputated(limb)) wounds(now, limb, health, state);
        }
        int raw = raw(player, health);
        if ((raw & Look.HEAD) != 0) {
            // It ran down the whole front.
            for (Limb limb : new Limb[] {Limb.HEAD, Limb.CHEST}) put(now, limb, Look.Sign.BLOOD, 1);
            for (Limb limb : new Limb[] {Limb.LEFT_ARM, Limb.RIGHT_ARM, Limb.LEFT_LEG, Limb.RIGHT_LEG}) put(now, limb, Look.Sign.BLOOD, Math.max(0.7F, state.blood[limb.ordinal()]));
        }
        Look.setRaw(now, raw);
        state.sent = now;
        Look look = new Look(now);
        Network.sendLook(player, look);
        return look;
    }

    /** Parts that are gone and still bleed. */
    private static int raw(ServerPlayer player, PlayerHealthData health) {
        int raw = Mauling.isBeheaded(player) ? Look.HEAD : 0;
        boolean bleeds = health.getLimbBleedRate(Limb.CHEST) * PER_MINUTE > 0.05F;
        if (!bleeds) return raw;
        if (health.isAmputated(Limb.LEFT_ARM)) raw |= Look.LEFT_ARM;
        if (health.isAmputated(Limb.RIGHT_ARM)) raw |= Look.RIGHT_ARM;
        if (health.isAmputated(Limb.LEFT_LEG)) raw |= Look.LEFT_LEG;
        if (health.isAmputated(Limb.RIGHT_LEG)) raw |= Look.RIGHT_LEG;
        return raw;
    }

    private static void put(byte[] into, Limb limb, Look.Sign sign, float amount) {
        // Anything at all shows at least a little.
        into[Look.index(limb, sign)] = (byte) (amount <= 0 ? 0 : Mth.clamp(Mth.ceil(amount * 15), 1, 15));
    }

    private static Limb below(Limb limb) {
        return switch (limb) {
            case HEAD -> Limb.CHEST;
            case LEFT_ARM -> Limb.LEFT_HAND;
            case RIGHT_ARM -> Limb.RIGHT_HAND;
            case LEFT_LEG -> Limb.LEFT_FOOT;
            case RIGHT_LEG -> Limb.RIGHT_FOOT;
            default -> null;
        };
    }

    /** One drop every few seconds from a scratch, a steady stream from an open artery. */
    private static void drip(ServerPlayer player, PlayerHealthData health, State state) {
        if (!Config.BLOOD_DRIPS.get()) return;
        for (Limb limb : Limb.values()) {
            float bleeding = health.getLimbBleedRate(limb) * PER_MINUTE;
            if (bleeding <= 0.01F) continue;
            float chance = Math.min(0.9F, 0.012F + bleeding * 0.32F) * (state.bandage[limb.ordinal()] > 0 ? 0.3F : 1);
            if (player.getRandom().nextFloat() >= chance) continue;
            Vec3 at = where(player, limb);
            int drops = 1 + (int) Math.min(3, bleeding * 1.2F);
            player.serverLevel().sendParticles(Registry.BLOOD_DROP.get(), at.x, at.y, at.z, drops, 0.07, 0.05, 0.07, 0);
        }
    }

    /** Roughly where a limb is, seen from the way the body faces. */
    private static Vec3 where(ServerPlayer player, Limb limb) {
        double side = switch (limb) {
            case LEFT_ARM, LEFT_HAND -> 0.36;
            case RIGHT_ARM, RIGHT_HAND -> -0.36;
            case LEFT_LEG, LEFT_FOOT -> 0.12;
            case RIGHT_LEG, RIGHT_FOOT -> -0.12;
            default -> 0;
        };
        double height = switch (limb) {
            case HEAD -> 0.86;
            case CHEST -> 0.62;
            case LEFT_ARM, RIGHT_ARM -> 0.6;
            case LEFT_HAND, RIGHT_HAND -> 0.4;
            case LEFT_LEG, RIGHT_LEG -> 0.28;
            default -> 0.06;
        };
        double yaw = Math.toRadians(player.yBodyRot);
        double front = limb == Limb.HEAD || limb == Limb.CHEST ? 0.16 : 0;
        return player.position().add(Math.cos(yaw) * side - Math.sin(yaw) * front, player.getBbHeight() * height,
                Math.sin(yaw) * side + Math.cos(yaw) * front);
    }
}
