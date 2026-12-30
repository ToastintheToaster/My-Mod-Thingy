package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.prosthetic.Prosthetics;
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
 * Burns and frostbite, 0 to 100 per limb. They never heal by themselves: until treated with a bruise
 * kit or relief cream they limit how far the limb's muscle and skin can recover.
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
    /** Surroundings colder than this slowly freeze uncovered limbs. */
    private static final float FREEZING_AIR = 26.0F;
    private static final float COLDEST_AIR = 18.0F;
    private static final float CHILLED_BODY = 36.0F;
    private static final float HYPOTHERMIA = 33.0F;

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
        if (player.tickCount % 20 == 0 && !player.isCreative() && !player.isSpectator()) freeze(player, health);
    }

    private static void freeze(Player player, PlayerHealthData health) {
        float body = health.getTemperature();
        float air = ((Holder) health).injuryAdaptation$surroundings();
        float cold = body < CHILLED_BODY ? Mth.clamp((FREEZING_AIR - air) / (FREEZING_AIR - COLDEST_AIR), 0, 1) * 0.5F : 0;
        if (body < HYPOTHERMIA) cold += 0.15F;
        if (cold <= 0) return;
        for (Limb limb : Limb.values()) addFrostbite(health, limb, cold * exposure(limb) * cover(player, limb));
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
