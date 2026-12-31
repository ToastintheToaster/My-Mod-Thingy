package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.compat.Ragdolls;
import com.injuryadaptation.mind.Fear;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;

/** Falling while limp hurts whatever hits the ground, instead of always the legs. */
public final class Landing {
    /** The parts a ragdoll is made of, in Ragdollified's order. */
    public enum Part { TORSO, HEAD, LEFT_LEG, RIGHT_LEG, LEFT_ARM, RIGHT_ARM }

    /** Blocks a second. A fall of three blocks ends a little below this. */
    public static final float HARMLESS = 9.0F;
    private static final float FASTEST = 45.0F;
    private static final float DAMAGE_PER_SPEED = 0.85F;
    /** Everything that hits within this time belongs to one landing. */
    private static final int ONE_LANDING = 14;
    /** How long to wait for the body to hit before treating it as an ordinary fall. */
    private static final int PATIENCE = 12;

    private static final class State {
        int since = -1000;
        int lastHit = -1000;
        float worst;
        float dealt;
        final Set<Part> hit = EnumSet.noneOf(Part.class);
        float waiting;
        int waitingSince;
        boolean letThrough;
    }

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private Landing() {}

    /** Prototype: Pain is about to hurt the legs. True to stop it, because the body tells better what was hit. */
    public static boolean takesOver(ServerPlayer player, float damage) {
        State state = STATES.computeIfAbsent(player, p -> new State());
        if (state.letThrough || !Ragdolls.wasLimp(player)) return false;
        if (player.tickCount - state.lastHit > PATIENCE) {
            state.waiting = Math.max(state.waiting, damage);
            state.waitingSince = player.tickCount;
        }
        return true;
    }

    public static void tick(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null || state.waiting <= 0 || player.tickCount - state.waitingSince < PATIENCE) return;
        float damage = state.waiting;
        state.waiting = 0;
        state.letThrough = true;
        try {
            Wounds.health(player).ifPresent(health -> health.handleFallDamage(damage, player));
        } finally {
            state.letThrough = false;
        }
    }

    /** The player's own game saw this part of their limp body hit something. */
    public static void onImpact(ServerPlayer player, Part part, float speed) {
        if (!Float.isFinite(speed) || speed <= HARMLESS || !Config.LIMB_FALLS.get() || !player.isAlive() || player.isCreative()
                || player.isSpectator() || !Ragdolls.wasLimp(player)) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        State state = STATES.computeIfAbsent(player, p -> new State());
        int now = player.tickCount;
        if (now - state.since > ONE_LANDING) {
            state.since = now;
            state.worst = state.dealt = 0;
            state.hit.clear();
        }
        state.lastHit = now;
        state.waiting = 0;
        if (!state.hit.add(part)) return;
        float force = (Math.min(FASTEST, speed) - HARMLESS) * DAMAGE_PER_SPEED;
        state.worst = Math.max(state.worst, force);
        // The first part takes most of it, the rest of the body shares what is left.
        float share = Math.min(force * (state.dealt == 0 ? 0.8F : 0.4F), state.worst * 1.3F - state.dealt);
        if (share <= 0.2F) return;
        state.dealt += share;
        hurt(player, health, part, share);
        Fear.startle(health, Math.min(15, share * 1.5F));
        Ragdolls.stayDown(player, 25 + (int) (share * 4));
    }

    private static void hurt(ServerPlayer player, PlayerHealthData health, Part part, float force) {
        RandomSource random = player.getRandom();
        boolean outer = random.nextFloat() < 0.4F;
        Limb limb = switch (part) {
            case TORSO -> Limb.CHEST;
            case HEAD -> Limb.HEAD;
            case LEFT_LEG -> outer ? Limb.LEFT_FOOT : Limb.LEFT_LEG;
            case RIGHT_LEG -> outer ? Limb.RIGHT_FOOT : Limb.RIGHT_LEG;
            case LEFT_ARM -> outer ? Limb.LEFT_HAND : Limb.LEFT_ARM;
            case RIGHT_ARM -> outer ? Limb.RIGHT_HAND : Limb.RIGHT_ARM;
        };
        float damage = health.applyLocationalArmor(limb, force, player, false, false, false, true);
        // The chest is sturdy; its muscle also keeps the lungs going.
        float muscle = limb == Limb.CHEST ? 0.9F : limb == Limb.HEAD ? 1.8F : 1.6F;
        health.applyMuscleDamage(limb, damage * muscle, player);
        health.applySkinDamage(limb, damage * 1.2F);
        health.applyPain(limb, damage * 6);
        if (damage > 5) health.applyBleedDamage(limb, damage * 0.6F, player);
        if (limb == Limb.HEAD) {
            health.setContiousness(Math.max(0, health.getContiousness() - damage * 7));
            boolean helmet = player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ArmorItem;
            if (!helmet) health.setBrainHealth(Math.max(1, health.getBrainHealth() - Mth.clamp((damage - 1) * 1.8F, 0, 45)));
        }
        health.isReducedDirty = true;
    }
}
