package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.temperature.HeatSources;
import com.injuryadaptation.temperature.Insulation;
import java.util.Optional;
import net.adinvas.prototype_pain.PlayerHealthProvider;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Burns and frostbite, 0 to 100 per limb. They limit how far the limb's muscle and skin can recover.
 * Bruise kits and relief cream treat both, ice packs treat burns and heat packs treat frostbite.
 * Fires thaw any frostbite, and mild frostbite goes away by itself; burns never heal by themselves.
 */
public final class Wounds {
    /** Implemented on PlayerHealthData. */
    public interface Holder {
        float[] injuryAdaptation$burns();

        float[] injuryAdaptation$frostbite();

        /** Surrounding temperature as last measured, heat sources included. */
        float injuryAdaptation$surroundings();
    }

    /** Each point of skin damage done by fire leaves this much burn. */
    private static final float BURN_PER_SKIN_DAMAGE = 1.2F;
    private static final float KIT_STRENGTH = 0.8F;
    private static final float CREAM_STRENGTH = 1.5F;
    /** One use of a heat or ice pack; a full pack has five. */
    private static final float PACK_STRENGTH = 25.0F;
    /** Frostbite only gets worse while the body is colder than this. */
    private static final float FREEZING_BODY = 30.0F;
    private static final float WARM_BODY = 35.0F;
    /** Heat, as measured by {@link HeatSources}, that counts as being near a fire. */
    private static final double FIRESIDE = 5.0;
    private static final float THAW_BY_FIRE = 0.6F;
    /** Frostbite up to this much heals by itself unless the body is freezing. */
    private static final float MILD_FROSTBITE = 30.0F;
    private static final float HEAL_MILD = 0.1F;
    private static final float HEAL_MILD_WHEN_WARM = 0.2F;
    private static final float MILD_COLD = 0.15F;
    /** Surroundings colder than this freeze uncovered limbs faster. */
    private static final float FREEZING_AIR = 26.0F;
    private static final float COLDEST_AIR = 18.0F;

    private Wounds() {}

    public static Optional<PlayerHealthData> health(Player player) {
        return player.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).resolve();
    }

    public static float burn(PlayerHealthData health, Limb limb) {
        return ((Holder) health).injuryAdaptation$burns()[limb.ordinal()];
    }

    public static float frostbite(PlayerHealthData health, Limb limb) {
        return ((Holder) health).injuryAdaptation$frostbite()[limb.ordinal()];
    }

    public static float severity(PlayerHealthData health, Limb limb) {
        return Math.min(100, burn(health, limb) + frostbite(health, limb));
    }

    public static float muscleCap(float severity) {
        return 100 - 0.6F * severity;
    }

    public static float skinCap(float severity) {
        return 100 - 0.85F * severity;
    }

    public static void addBurn(PlayerHealthData health, Limb limb, float skinDamage) {
        add(health, ((Holder) health).injuryAdaptation$burns(), limb,
                skinDamage * BURN_PER_SKIN_DAMAGE * Config.BURN_RATE.get().floatValue());
    }

    public static void addFrostbite(PlayerHealthData health, Limb limb, float amount) {
        add(health, ((Holder) health).injuryAdaptation$frostbite(), limb, amount * Config.FROSTBITE_RATE.get().floatValue());
    }

    private static void add(PlayerHealthData health, float[] wounds, Limb limb, float amount) {
        if (amount <= 0 || !isFlesh(health, limb)) return;
        wounds[limb.ordinal()] = Math.min(100, wounds[limb.ordinal()] + amount);
        health.isReducedDirty = true;
    }

    public static void clear(PlayerHealthData health, Limb limb) {
        ((Holder) health).injuryAdaptation$burns()[limb.ordinal()] = 0;
        ((Holder) health).injuryAdaptation$frostbite()[limb.ordinal()] = 0;
        health.isReducedDirty = true;
    }

    public static void treatWithKit(PlayerHealthData health, Limb limb, float amountUsed) {
        treat(health, limb, amountUsed * KIT_STRENGTH);
    }

    public static void treatWithCream(PlayerHealthData health, Limb limb, float millilitres) {
        treat(health, limb, millilitres * CREAM_STRENGTH);
    }

    public static void useHeatPack(PlayerHealthData health, Limb limb) {
        reduce(health, ((Holder) health).injuryAdaptation$frostbite(), limb, PACK_STRENGTH);
    }

    public static void useIcePack(PlayerHealthData health, Limb limb) {
        reduce(health, ((Holder) health).injuryAdaptation$burns(), limb, PACK_STRENGTH);
    }

    private static void reduce(PlayerHealthData health, float[] wounds, Limb limb, float amount) {
        if (wounds[limb.ordinal()] <= 0) return;
        wounds[limb.ordinal()] = Math.max(0, wounds[limb.ordinal()] - amount);
        health.isReducedDirty = true;
    }

    /** Burns first, then whatever is left goes to frostbite. */
    private static void treat(PlayerHealthData health, Limb limb, float amount) {
        float[] burns = ((Holder) health).injuryAdaptation$burns();
        float[] frostbite = ((Holder) health).injuryAdaptation$frostbite();
        int i = limb.ordinal();
        float onBurn = Math.min(burns[i], amount);
        burns[i] -= onBurn;
        frostbite[i] = Math.max(0, frostbite[i] - (amount - onBurn));
        health.isReducedDirty = true;
    }

    /** Server side, every tick after Prototype: Pain has healed and updated the limbs. */
    public static void tick(Player player, PlayerHealthData health) {
        for (Limb limb : Limb.values()) {
            float burn = burn(health, limb);
            float frost = frostbite(health, limb);
            if (burn <= 0 && frost <= 0) continue;
            if (!isFlesh(health, limb)) {
                clear(health, limb);
                continue;
            }
            float severity = Math.min(100, burn + frost);
            if (health.getLimbMuscleHealth(limb) > muscleCap(severity)) health.setLimbMuscleHealth(limb, muscleCap(severity));
            if (health.getLimbSkinHealth(limb) > skinCap(severity)) health.setLimbSkinHealth(limb, skinCap(severity));
            // Frostbitten limbs go numb, so they hurt less than burnt ones.
            float ache = burn * 0.3F + frost * 0.15F;
            if (health.getLimbPain(limb) < ache) health.setLimbPain(limb, ache);
        }
        if (player.tickCount % 20 == 0 && !player.isCreative() && !player.isSpectator()) freezeOrThaw(player, health);
    }

    /** Once a second. */
    private static void freezeOrThaw(Player player, PlayerHealthData health) {
        float body = health.getTemperature();
        float[] frostbite = ((Holder) health).injuryAdaptation$frostbite();
        boolean bitten = false;
        for (float value : frostbite) bitten |= value > 0;
        if (!bitten && body >= FREEZING_BODY) return;

        if (HeatSources.warmth(player) >= FIRESIDE) {
            for (Limb limb : Limb.values()) reduce(health, frostbite, limb, THAW_BY_FIRE);
        } else if (body >= FREEZING_BODY) {
            float heal = body >= WARM_BODY ? HEAL_MILD_WHEN_WARM : HEAL_MILD;
            for (Limb limb : Limb.values()) {
                if (frostbite[limb.ordinal()] <= MILD_FROSTBITE) reduce(health, frostbite, limb, heal);
            }
        } else {
            float air = ((Holder) health).injuryAdaptation$surroundings();
            float cold = MILD_COLD + Mth.clamp((FREEZING_AIR - air) / (FREEZING_AIR - COLDEST_AIR), 0, 1) * 0.5F;
            for (Limb limb : Limb.values()) addFrostbite(health, limb, cold * exposure(limb) * cover(player, limb));
        }
    }

    public static boolean isFreezing(PlayerHealthData health) {
        return health.getTemperature() < FREEZING_BODY;
    }

    /** Fingers and toes go first. */
    private static float exposure(Limb limb) {
        return switch (limb) {
            case LEFT_HAND, RIGHT_HAND, LEFT_FOOT, RIGHT_FOOT -> 1.0F;
            case HEAD -> 0.5F;
            case LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG -> 0.4F;
            default -> 0.15F;
        };
    }

    private static float cover(Player player, Limb limb) {
        EquipmentSlot slot = switch (limb) {
            case HEAD -> EquipmentSlot.HEAD;
            case LEFT_LEG, RIGHT_LEG -> EquipmentSlot.LEGS;
            case LEFT_FOOT, RIGHT_FOOT -> EquipmentSlot.FEET;
            default -> EquipmentSlot.CHEST;
        };
        ItemStack armor = player.getItemBySlot(slot);
        if (armor.isEmpty()) return 1.0F;
        // 0 for bare metal, about 4 for leather and wool.
        float warmth = Insulation.improve(armor.getItem(), player.level(), 0);
        return warmth > 0 ? Mth.clamp(1.0F - warmth / 5.0F, 0.15F, 1.0F) : 0.85F;
    }

    private static boolean isFlesh(PlayerHealthData health, Limb limb) {
        return !health.isAmputated(limb) && Prosthetics.covering((Prosthetics.Holder) health, limb).isEmpty();
    }
}
