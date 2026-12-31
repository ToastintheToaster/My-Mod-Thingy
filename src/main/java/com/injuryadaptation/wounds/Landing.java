package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.compat.Ragdolls;
import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.rope.Ropes;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Falling while limp hurts whatever hits the ground, instead of always the legs. */
public final class Landing {
    /** The parts a ragdoll is made of, in Ragdollified's order. */
    public enum Part { TORSO, HEAD, LEFT_LEG, RIGHT_LEG, LEFT_ARM, RIGHT_ARM }

    /** Slower contacts than this, in blocks a second, are only the body rolling about. */
    public static final float NOTICED = 3.5F;
    /** Hitting something harmlessly fast, whatever the height: a wall, say. */
    private static final float HARMLESS_SPEED = 9.0F;
    private static final float FASTEST = 45.0F;
    private static final float DAMAGE_PER_SPEED = 0.85F;
    private static final float HARMLESS_FALL = 3.5F;
    private static final float DAMAGE_PER_BLOCK = 0.8F;
    private static final float MOST_DAMAGE = 40.0F;
    /** Everything that hits within this time belongs to one landing. */
    private static final int ONE_LANDING = 14;
    /** How long a body lies still before the fall counts as over. */
    private static final int STILL = 7;

    private static final class State {
        /** The highest point since the player last stood or lay somewhere. */
        double top = Double.NaN;
        double lastY;
        int still;
        int landingSince = -1000;
        /** Damage of the whole landing, and how much of it has been dealt. */
        float force;
        float dealt;
        final Set<Part> hit = EnumSet.noneOf(Part.class);
    }

    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private Landing() {}

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player, p -> new State());
    }

    /** Prototype: Pain is about to hurt the legs. True to stop it, because the body tells better what was hit. */
    public static boolean takesOver(ServerPlayer player) {
        return Config.LIMB_FALLS.get() && Ragdolls.wasLimp(player);
    }

    /** Landed standing up, perhaps with a roll: that hurt already, or didn't. Falling over afterwards isn't another fall. */
    public static void onLanded(ServerPlayer player) {
        if (!Ragdolls.wasLimp(player)) state(player).top = player.getY();
    }

    /** Every tick: remembers how far the player has fallen, and catches falls whose impact nobody reported. */
    public static void tick(ServerPlayer player) {
        State state = state(player);
        double y = player.getY();
        double moved = y - state.lastY;
        state.lastY = y;
        boolean limp = Ragdolls.wasLimp(player);
        if (Double.isNaN(state.top) || Math.abs(moved) > 8 || !limp && player.onGround() || player.isInWater()
                || player.isFallFlying() || player.getAbilities().flying || player.isPassenger() || Ropes.isHolding(player)) {
            state.top = y;
            state.still = 0;
            return;
        }
        state.top = Math.max(state.top, y);
        state.still = Math.abs(moved) < 0.08 ? state.still + 1 : 0;
        if (!limp || state.still < STILL) return;
        if (fallForce(player, state) > 0) {
            // The body came down somewhere without a report: let chance decide.
            Part[] parts = Part.values();
            land(player, parts[player.getRandom().nextInt(parts.length)], fallForce(player, state));
        }
        state.top = y;
    }

    private static float fallForce(ServerPlayer player, State state) {
        return (float) Math.max(0, state.top - player.getY() - HARMLESS_FALL) * DAMAGE_PER_BLOCK * softness(player);
    }

    private static float softness(ServerPlayer player) {
        BlockState ground = player.level().getBlockState(player.getOnPos());
        if (ground.is(Blocks.AIR)) ground = player.level().getBlockState(player.blockPosition().below());
        if (ground.is(Blocks.SLIME_BLOCK)) return 0;
        if (ground.is(Blocks.HAY_BLOCK) || ground.is(Blocks.HONEY_BLOCK) || ground.is(Blocks.POWDER_SNOW)) return 0.2F;
        return ground.is(BlockTags.BEDS) || ground.is(BlockTags.WOOL) ? 0.5F : 1;
    }

    /** The player's own game saw this part of their limp body hit something. */
    public static void onImpact(ServerPlayer player, Part part, float speed) {
        if (!Float.isFinite(speed) || speed < NOTICED || player.isInWater() || !Ragdolls.wasLimp(player)) return;
        State state = state(player);
        // In the middle of a fall an arm may brush a wall; that isn't the landing.
        boolean stopping = player.getY() - state.lastY > -0.35 || lowOver(player);
        float bySpeed = Math.max(0, Math.min(FASTEST, speed) - HARMLESS_SPEED) * DAMAGE_PER_SPEED;
        land(player, part, stopping ? Math.max(bySpeed * softness(player), fallForce(player, state)) : bySpeed);
    }

    private static boolean lowOver(ServerPlayer player) {
        return !player.level().noCollision(player, player.getBoundingBox().move(0, -1.2, 0));
    }

    private static void land(ServerPlayer player, Part part, float force) {
        if (!Config.LIMB_FALLS.get() || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        State state = state(player);
        int now = player.tickCount;
        if (now - state.landingSince > ONE_LANDING || now < state.landingSince) {
            if (force <= 0.2F) return;
            state.landingSince = now;
            state.force = state.dealt = 0;
            state.hit.clear();
        }
        state.force = Math.min(MOST_DAMAGE, Math.max(state.force, force));
        if (state.hit.contains(part)) return;
        // What lands first takes most of it, the rest of the body shares what is left.
        float share = Math.min(state.force * (state.hit.isEmpty() ? 0.75F : 0.25F), state.force * 1.25F - state.dealt);
        if (share <= 0.2F) return;
        if (state.hit.isEmpty()) Fumbles.onHardFall(player, state.force);
        state.hit.add(part);
        state.dealt += share;
        state.top = player.getY();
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
