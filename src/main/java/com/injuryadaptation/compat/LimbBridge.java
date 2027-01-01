package com.injuryadaptation.compat;

import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.zombie.ZombieLegs;
import com.raiiiden.ragdollified.RagdollPart;
import com.raiiiden.ragdollified.api.RagdollifiedServerApi;
import java.util.Map;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The only class that touches Ragdollified itself; loaded only when it is installed. Its bodies have whole arms and legs only. */
final class LimbBridge {
    private static final Map<Limb, RagdollPart> PARTS = Map.of(
            Limb.LEFT_ARM, RagdollPart.LEFT_ARM, Limb.RIGHT_ARM, RagdollPart.RIGHT_ARM,
            Limb.LEFT_LEG, RagdollPart.LEFT_LEG, Limb.RIGHT_LEG, RagdollPart.RIGHT_LEG);
    private static final int LIES_FOR_TICKS = 1200;

    private static final RagdollPart HEAD = head();

    private LimbBridge() {}

    private static RagdollPart head() {
        for (RagdollPart part : RagdollPart.values()) if (part.name().equals("HEAD")) return part;
        return null;
    }

    static void dropHead(Player player) {
        if (HEAD != null) RagdollifiedServerApi.spawnDetachedLimb(player, HEAD, new Vec3(player.getRandom().nextGaussian(), 2.5, player.getRandom().nextGaussian()), LIES_FOR_TICKS);
    }

    static void register() {
        RagdollifiedServerApi.addSeveredPartProvider(LimbBridge::missingParts);
    }

    /** A fitted prosthetic keeps the limb. */
    private static int missingParts(LivingEntity entity) {
        int legs = ZombieLegs.of(entity);
        if (legs != 0) {
            return ((legs & ZombieLegs.LOST_LEFT) != 0 ? RagdollPart.LEFT_LEG.bit() : 0) | ((legs & ZombieLegs.LOST_RIGHT) != 0 ? RagdollPart.RIGHT_LEG.bit() : 0);
        }
        if (!(entity instanceof Player player)) return 0;
        int mask = 0;
        for (Map.Entry<Limb, RagdollPart> entry : PARTS.entrySet()) {
            if (Prosthetics.isMissing(player, entry.getKey()) && Prosthetics.covering(player, entry.getKey()).isEmpty()) {
                mask |= entry.getValue().bit();
            }
        }
        if (HEAD != null && Mauling.isBeheaded(player)) mask |= HEAD.bit();
        return mask;
    }

    static void dropLeg(LivingEntity zombie, boolean right) {
        if (!RagdollifiedServerApi.supportsAmputation(zombie)) return;
        RagdollifiedServerApi.spawnDetachedLimb(zombie, right ? RagdollPart.RIGHT_LEG : RagdollPart.LEFT_LEG,
                new Vec3(zombie.getRandom().nextGaussian(), 1.5, zombie.getRandom().nextGaussian()), LIES_FOR_TICKS);
    }

    static void drop(Player player, Limb limb) {
        RagdollPart part = PARTS.get(limb);
        if (part == null) return;
        Vec3 look = player.getLookAngle();
        RagdollifiedServerApi.spawnDetachedLimb(player, part, new Vec3(look.x * 1.5, 1.0, look.z * 1.5), LIES_FOR_TICKS);
    }
}
