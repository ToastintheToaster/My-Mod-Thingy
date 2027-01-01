package com.injuryadaptation.wounds;

import com.injuryadaptation.PainBridge;
import com.injuryadaptation.compat.Ragdolls;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.ModSounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Blocks;

/** Cutting off a limb with a sword. The minigame reports how far the cut is; the damage happens here. */
public final class Amputation {
    private static final class Cut {
        UUID target;
        Limb limb;
        float progress;
        long lastUpdate;
        float wear;
    }

    private static final Map<Player, Cut> CUTS = new WeakHashMap<>();
    /** The fastest a cut can deepen in one report, so it can't be skipped. */
    private static final float MOST_PER_UPDATE = 0.12F;
    private static final int TICKS_BETWEEN_UPDATES = 3;

    private Amputation() {}

    public static boolean isBlade(ItemStack stack) {
        return stack.getItem() instanceof SwordItem;
    }

    /** Better swords cut faster: about 0.6 for wood, 0.9 for iron and 1.1 for netherite. */
    public static float sharpness(ItemStack stack) {
        if (!(stack.getItem() instanceof SwordItem sword)) return 0;
        float base = sword.getTier() == Tiers.WOOD || sword.getTier() == Tiers.GOLD ? 0.6F : 0.4F + 0.1F * sword.getDamage();
        return Math.min(1.8F, Math.max(0.5F, base));
    }

    /** Null when allowed, otherwise the end of a translation key saying why not. */
    public static String refusal(Player cutter, Player target, Limb limb, InteractionHand hand) {
        if (limb == Limb.HEAD || limb == Limb.CHEST) return "vital";
        PlayerHealthData health = Wounds.health(target).orElse(null);
        if (health == null || ((Prosthetics.Holder) health).injuryAdaptation$isMissing(limb)
                || !Prosthetics.covering((Prosthetics.Holder) health, limb).isEmpty()) return "missing";
        if (cutter == target && limb != Limb.LEFT_LEG && limb != Limb.RIGHT_LEG && limb != Limb.LEFT_FOOT && limb != Limb.RIGHT_FOOT) {
            HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? cutter.getMainArm() : cutter.getMainArm().getOpposite();
            boolean left = limb == Limb.LEFT_ARM || limb == Limb.LEFT_HAND;
            if (left == (arm == HumanoidArm.LEFT)) return "same_arm";
        }
        return null;
    }

    /** Server side: the minigame moved on. */
    public static void update(ServerPlayer cutter, Player target, Limb limb, InteractionHand hand, float progress) {
        ItemStack blade = cutter.getItemInHand(hand);
        if (!isBlade(blade) || !Float.isFinite(progress) || refusal(cutter, target, limb, hand) != null
                || PainBridge.isUnconscious(cutter) || target != cutter && !cutter.canHarmPlayer(target)) return;
        PlayerHealthData health = Wounds.health(target).orElse(null);
        if (health == null) return;

        long now = cutter.level().getGameTime();
        Cut cut = CUTS.get(cutter);
        if (cut == null || progress < cut.progress || cut.limb != limb || !target.getUUID().equals(cut.target)) {
            cut = new Cut();
            cut.target = target.getUUID();
            cut.limb = limb;
            CUTS.put(cutter, cut);
        } else if (now - cut.lastUpdate < TICKS_BETWEEN_UPDATES) {
            return;
        }
        float step = Math.min(progress - cut.progress, MOST_PER_UPDATE);
        if (step <= 0) return;
        cut.progress += step;
        cut.lastUpdate = now;

        float left = 100 * (1 - cut.progress);
        health.setLimbMuscleHealth(limb, Math.min(health.getLimbMuscleHealth(limb), left));
        health.setLimbSkinHealth(limb, Math.min(health.getLimbSkinHealth(limb), left));
        health.setLimbPain(limb, Math.min(200, health.getLimbPain(limb) + step * 110));
        health.setLimbBleedRate(limb, Math.max(health.getLimbBleedRate(limb), cut.progress * health.getMAX_BLEED_RATE() * 0.4F));
        health.setAdrenaline(Math.max(health.getAdrenaline(), 60));
        cutter.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                target.getX(), target.getY() + 0.8, target.getZ(), 4, 0.2, 0.2, 0.2, 0.0);

        cut.wear += step * 10;
        int damage = (int) cut.wear;
        cut.wear -= damage;
        if (damage > 0) blade.hurtAndBreak(damage, cutter, p -> p.broadcastBreakEvent(hand));
        if (cut.progress >= 0.999F) {
            CUTS.remove(cutter);
            sever(target, health, limb);
        }
    }

    private static void sever(Player target, PlayerHealthData health, Limb limb) {
        tearOff(target, health, limb, 0.4F);
    }

    /** Takes a limb off. Bleeding is compared to the worst that Prototype: Pain gives a single wound. */
    public static void tearOff(Player target, PlayerHealthData health, Limb limb, float bleeding) {
        health.dismember(limb);
        Ragdolls.dropLimb(target, limb);
        Wounds.clear(health, limb);
        for (Limb stump : limb.getConnectedLimbs()) {
            // An arm also touches its hand, which just went with it.
            if (Prosthetics.parent(stump) == limb) continue;
            health.setLimbSkinHealth(stump, Math.min(health.getLimbSkinHealth(stump), 60));
            health.setLimbBleedRate(stump, Math.max(health.getLimbBleedRate(stump), health.getMAX_BLEED_RATE() * bleeding));
            health.setLimbPain(stump, Math.max(health.getLimbPain(stump), 100));
        }
        health.setAdrenaline(Math.max(health.getAdrenaline(), 125));
        health.isReducedDirty = true;
        target.level().playSound(null, target.blockPosition(), ModSounds.AMPUTATION.get(), target.getSoundSource(), 1.0F, 1.0F);
    }
}
