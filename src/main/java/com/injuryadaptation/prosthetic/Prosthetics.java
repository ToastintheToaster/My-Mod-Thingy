package com.injuryadaptation.prosthetic;

import java.util.Map;
import java.util.Optional;
import net.adinvas.prototype_pain.PlayerHealthProvider;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Fitted prosthetics live inside Prototype: Pain's own health data (see PlayerHealthDataMixin),
 * so they save and reach other players along with it. A fitted limb counts as present to
 * Prototype: Pain; use {@link #isMissing} to ask about the real one.
 */
public final class Prosthetics {
    /** Implemented on PlayerHealthData. */
    public interface Holder {
        Map<Limb, ItemStack> injuryAdaptation$prosthetics();

        boolean injuryAdaptation$isMissing(Limb limb);
    }

    /** Where a prosthetic can go. Whole limbs come before their ends. */
    public static final Limb[] SLOTS = {
        Limb.RIGHT_ARM, Limb.LEFT_ARM, Limb.RIGHT_HAND, Limb.LEFT_HAND,
        Limb.RIGHT_LEG, Limb.LEFT_LEG, Limb.RIGHT_FOOT, Limb.LEFT_FOOT
    };

    public static Optional<Holder> data(Player player) {
        return player.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).resolve().map(d -> (Holder) d);
    }

    /** The arm above a hand or the leg above a foot; null for anything else. */
    @Nullable
    public static Limb parent(Limb limb) {
        return switch (limb) {
            case LEFT_HAND -> Limb.LEFT_ARM;
            case RIGHT_HAND -> Limb.RIGHT_ARM;
            case LEFT_FOOT -> Limb.LEFT_LEG;
            case RIGHT_FOOT -> Limb.RIGHT_LEG;
            default -> null;
        };
    }

    /** A hand on a missing arm belongs to the arm's slot. */
    public static Limb slotFor(Holder data, Limb limb) {
        Limb parent = parent(limb);
        return parent != null && data.injuryAdaptation$isMissing(parent) ? parent : limb;
    }

    /** The prosthetic standing in for this limb, or empty. */
    public static ItemStack covering(Holder data, Limb limb) {
        Limb slot = slotFor(data, limb);
        if (!data.injuryAdaptation$isMissing(slot)) return ItemStack.EMPTY;
        return data.injuryAdaptation$prosthetics().getOrDefault(slot, ItemStack.EMPTY);
    }

    public static ItemStack covering(Player player, Limb limb) {
        return data(player).map(d -> covering(d, limb)).orElse(ItemStack.EMPTY);
    }

    public static boolean isMissing(Player player, Limb limb) {
        return data(player).map(d -> d.injuryAdaptation$isMissing(limb)).orElse(false);
    }

    public static boolean canFit(Player player, Limb limb) {
        return data(player).map(d -> isSlot(limb) && slotFor(d, limb) == limb && d.injuryAdaptation$isMissing(limb)
                && covering(d, limb).isEmpty()).orElse(false);
    }

    private static boolean isSlot(Limb limb) {
        return limb != Limb.HEAD && limb != Limb.CHEST;
    }

    /** Server side. The caller has already taken the item from whoever is fitting it. */
    public static void fit(Player wearer, Limb slot, ItemStack prosthetic) {
        wearer.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).ifPresent(health -> {
            clearInjuries(health, slot);
            for (Limb limb : SLOTS) {
                if (parent(limb) == slot) clearInjuries(health, limb);
            }
            ((Holder) health).injuryAdaptation$prosthetics().put(slot, prosthetic);
            health.isReducedDirty = true;
        });
        wearer.level().playSound(null, wearer.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, wearer.getSoundSource(), 1.0F, 0.9F);
    }

    /** Server side. */
    public static void remove(Player wearer, Limb slot) {
        wearer.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).ifPresent(health -> {
            ItemStack stack = ((Holder) health).injuryAdaptation$prosthetics().remove(slot);
            health.isReducedDirty = true;
            if (stack != null && !stack.isEmpty()) wearer.getInventory().placeItemBackInInventory(stack);
        });
    }

    /** Hands back prosthetics whose limb regrew, or whose arm or leg was lost above them. */
    public static void returnLoose(Player wearer) {
        data(wearer).ifPresent(d -> {
            if (d.injuryAdaptation$prosthetics().isEmpty()) return;
            for (Limb limb : SLOTS) {
                if (d.injuryAdaptation$prosthetics().containsKey(limb)
                        && (!d.injuryAdaptation$isMissing(limb) || slotFor(d, limb) != limb)) {
                    remove(wearer, limb);
                }
            }
        });
    }

    /** The held prosthetic if there is one, otherwise the strongest one carried. */
    public static ItemStack findCarried(Player player) {
        if (player.getMainHandItem().getItem() instanceof ProstheticItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof ProstheticItem) return player.getOffhandItem();
        ItemStack best = ItemStack.EMPTY;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof ProstheticItem item
                    && (best.isEmpty() || item.tier().compareTo(((ProstheticItem) best.getItem()).tier()) > 0)) {
                best = stack;
            }
        }
        return best;
    }

    private static void clearInjuries(PlayerHealthData health, Limb limb) {
        health.setLimbBleedRate(limb, 0);
        health.setLimbFracture(limb, 0);
        health.setLimbDislocation(limb, 0);
        health.setLimbInfection(limb, 0);
        health.setLimbShrapnell(limb, 0);
        health.setLimbPain(limb, 0);
    }

    private Prosthetics() {}
}
