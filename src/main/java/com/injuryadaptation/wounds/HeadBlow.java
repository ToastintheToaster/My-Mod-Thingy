package com.injuryadaptation.wounds;

import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;

/** Falling blocks, anvils and stalactites land on the head instead of a random limb. */
public final class HeadBlow {
    private static final float HEAVIEST = 20.0F;
    /** What still reaches the rest of the body. */
    private static final float GLANCING = 0.2F;

    private HeadBlow() {}

    /** Returns the damage left for Prototype: Pain to spread over the body. */
    public static float hit(ServerPlayer player, float damage) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null || player.isCreative() || damage <= 0) return damage;
        // Hits right after another one don't count, the same as in the rest of the game.
        float force = Math.min(HEAVIEST, damage) * helmet(player);
        health.applySkinDamage(Limb.HEAD, force * 4);
        health.applyMuscleDamage(Limb.HEAD, force * 3.5F, player);
        health.applyBleedDamage(Limb.HEAD, force, player);
        health.applyPain(Limb.HEAD, force * 6);
        health.setContiousness(Math.max(0, health.getContiousness() - force * 5));
        health.setBrainHealth(Math.max(1, health.getBrainHealth() - force * 0.8F));
        health.isReducedDirty = true;
        return damage * GLANCING;
    }

    private static float helmet(ServerPlayer player) {
        if (!(player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ArmorItem armor)) return 1;
        return Mth.clamp(1 - armor.getDefense() * 0.15F - armor.getToughness() * 0.05F, 0.35F, 0.9F);
    }
}
