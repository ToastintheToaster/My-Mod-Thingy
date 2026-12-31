package com.injuryadaptation.wounds;

import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.ModSounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/** Bones break audibly. Prototype: Pain has the sound, but asks for it where nobody can hear it. */
public final class BoneSnap {
    private static final Map<ServerPlayer, Integer> BROKEN = new WeakHashMap<>();

    private BoneSnap() {}

    public static void tick(ServerPlayer player) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        int broken = 0;
        for (Limb limb : Limb.values()) {
            if (!health.isAmputated(limb) && health.getLimbFracture(limb) > 0) broken |= 1 << limb.ordinal();
        }
        Integer before = BROKEN.put(player, broken);
        if (before == null || (broken & ~before) == 0 || player.isSpectator()) return;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BROKEN_BONE.get(), SoundSource.PLAYERS, 1.0F,
                0.92F + player.getRandom().nextFloat() * 0.16F);
    }
}
