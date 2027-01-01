package com.injuryadaptation.compat;

import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;

/** Deeperslate's jaw traps close on a leg, and nowhere else. */
public final class JawTraps {
    private static final String BITE = "deeperslate.jaw_trap";
    private static final float BREAKS = 0.4F;

    private JawTraps() {}

    /** True if the bite was dealt with here. */
    public static boolean bite(ServerPlayer player, DamageSource source, float damage) {
        if (!BITE.equals(source.getMsgId()) || player.isCreative()) return false;
        return Wounds.health(player).map(health -> {
            boolean left = player.getRandom().nextBoolean();
            Limb limb = player.getRandom().nextInt(3) == 0 ? left ? Limb.LEFT_FOOT : Limb.RIGHT_FOOT : left ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            if (health.isAmputated(limb) || !Prosthetics.covering((Prosthetics.Holder) health, limb).isEmpty()) return true;
            health.applySkinDamage(limb, damage * 6);
            health.applyMuscleDamage(limb, damage * 3.5F, player);
            health.applyBleedDamage(limb, damage * 2, player);
            health.applyPain(limb, 45);
            if (player.getRandom().nextFloat() < BREAKS) health.setLimbFracture(limb, Math.max(health.getLimbFracture(limb), 55));
            health.isReducedDirty = true;
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1, 1);
            player.indicateDamage(0, 0);
            return true;
        }).orElse(false);
    }
}
