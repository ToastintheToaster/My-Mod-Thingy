package com.injuryadaptation.compat;

import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.mind.Mind;
import com.injuryadaptation.wounds.Amputation;
import com.injuryadaptation.wounds.Wounds;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.ModSounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/** What Deeperslate's Reacher does to the body it holds. That mod finds these methods by name, so they must keep their shape. */
public final class Mauling {
    private static final Limb[] LIMBS = {Limb.LEFT_ARM, Limb.RIGHT_ARM, Limb.LEFT_LEG, Limb.RIGHT_LEG};
    /** In the answer of {@link #state}, after one bit for each limb that is still there. */
    private static final int OUT_COLD = 16;
    /** Compared to the worst bleeding that Prototype: Pain gives a single wound. */
    private static final float GUSHING = 1;
    /** Litres a minute from a torn artery, on top of what Prototype: Pain allows a wound. Half of it is left after a minute. */
    private static final float ARTERY = 1.5F;
    private static final float JAW = 0.9F;
    private static final float CLOTS = 0.99942F;
    private static final int OUT_FOR = 20 * 25;

    private record Artery(Limb stump, float perTick) {}

    private static final Map<PlayerHealthData, Artery> ARTERIES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Player, Integer> KNOCKED_OUT = new WeakHashMap<>();
    private static final Set<Player> BEHEADED = Collections.newSetFromMap(new WeakHashMap<>());

    private Mauling() {}

    public static boolean isBeheaded(Player player) {
        return BEHEADED.contains(player) && player.isDeadOrDying();
    }

    /** Bleeding from arteries, in litres a tick. Bandaging what is left of the limb stops it. */
    public static float gushing(PlayerHealthData health) {
        Artery artery = ARTERIES.get(health);
        if (artery == null || health.getTourniquet(artery.stump)) return 0;
        return artery.perTick * Mth.clamp(health.getLimbBleedRate(artery.stump) / (health.getMAX_BLEED_RATE() * 0.15F), 0, 1);
    }

    private static void open(PlayerHealthData health, Limb stump, float perMinute) {
        Artery before = ARTERIES.get(health);
        ARTERIES.put(health, new Artery(stump, Math.min(2.4F / 1200, (before == null ? 0 : before.perTick) + perMinute / 1200)));
    }

    /** Every tick. */
    public static void tick(ServerPlayer player) {
        Integer until = KNOCKED_OUT.get(player);
        if (ARTERIES.isEmpty() && until == null) return;
        Wounds.health(player).ifPresent(health -> {
            ARTERIES.computeIfPresent(health, (h, artery) -> !player.isAlive() || artery.perTick < 0.05F / 1200 ? null : new Artery(artery.stump, artery.perTick * CLOTS));
            if (until == null) return;
            if (!player.isAlive() || player.isCreative() || player.tickCount > until || until - player.tickCount > OUT_FOR) {
                KNOCKED_OUT.remove(player);
                return;
            }
            health.setAdrenaline(0);
            health.setContiousness(Math.min(health.getContiousness(), 4));
        });
    }

    /** Which limbs can be torn off, and whether the player is unconscious. */
    public static int state(ServerPlayer player) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return 15;
        int state = health.getContiousness() <= 10 ? OUT_COLD : 0;
        for (int i = 0; i < LIMBS.length; i++) if (!health.isAmputated(LIMBS[i])) state |= 1 << i;
        return state;
    }

    /** First out of its joint, then broken, then gone. True once there is nothing left to pull at. */
    public static boolean tear(ServerPlayer player, int which, int stage) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        Limb limb = LIMBS[which & 3];
        if (health == null || health.isAmputated(limb)) return true;
        if (!Prosthetics.covering(player, limb).isEmpty()) {
            // That comes off much easier than the real thing.
            Prosthetics.remove(player, limb);
            return true;
        }
        if (stage >= 3) {
            Amputation.tearOff(player, health, limb, GUSHING);
            open(health, Limb.CHEST, ARTERY);
            shock(player, health, 110);
            spray(player, 40);
            return true;
        }
        boolean first = stage <= 1;
        wound(health, limb, first ? 22 : 30, first ? 26 : 34, first ? 0.15F : 0.45F);
        if (first) health.setLimbDislocation(limb, Math.max(health.getLimbDislocated(limb), 70));
        else health.setLimbFracture(limb, Math.max(health.getLimbFracture(limb), 80));
        health.applyPain(limb, first ? 60 : 90);
        shock(player, health, first ? 80 : 95);
        crack(player);
        spray(player, first ? 6 : 16);
        return false;
    }

    /** It chews: the jaw comes loose, then the eyes go, then the jaw, and in the end the whole head. */
    public static boolean bite(ServerPlayer player, int stage) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return true;
        RandomSource random = player.getRandom();
        // A helmet has to go first.
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet.isEmpty() && stage < 5) {
            player.setItemSlot(EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
            player.drop(helmet, true, false);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, player.getSoundSource(), 1, 0.7F);
            shock(player, health, 70);
            return false;
        }
        if (stage >= 5) {
            behead(player);
            return true;
        }
        boolean left = health.isLeftEyeBlind();
        boolean right = health.isRightEyeBlind();
        wound(health, Limb.HEAD, 20, 14, 0.3F);
        if (stage == 1) {
            if (random.nextBoolean()) health.setLimbDislocation(Limb.HEAD, Math.max(health.getLimbDislocated(Limb.HEAD), 70));
            else health.setLimbFracture(Limb.HEAD, Math.max(health.getLimbFracture(Limb.HEAD), 55));
            crack(player);
        } else if (stage < 4 && !(left && right)) {
            if (left || !right && random.nextBoolean()) health.setRightEyeBlind(true);
            else health.setLeftEyeBlind(true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, player.getSoundSource(), 1, 1.4F);
        } else {
            health.setMouthRemoved(true);
            health.setLimbBleedRate(Limb.HEAD, Math.max(health.getLimbBleedRate(Limb.HEAD), health.getMAX_BLEED_RATE() * GUSHING));
            open(health, Limb.HEAD, JAW);
            player.level().playSound(null, player.blockPosition(), ModSounds.AMPUTATION.get(), player.getSoundSource(), 1, 1.1F);
            crack(player);
        }
        health.applyPain(Limb.HEAD, 70);
        shock(player, health, 95);
        spray(player, stage == 4 ? 30 : 12);
        return false;
    }

    /** Against the rock: bones break, and sooner or later the lights go out. */
    public static boolean slam(ServerPlayer player, int count) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return true;
        RandomSource random = player.getRandom();
        for (int i = 0; i < 2; i++) {
            Limb limb = Limb.values()[random.nextInt(Limb.values().length)];
            if (health.isAmputated(limb)) continue;
            boolean vital = limb == Limb.HEAD || limb == Limb.CHEST;
            wound(health, limb, 12, vital ? 12 : 26, 0.12F);
            health.applyPain(limb, 45);
            if (random.nextFloat() < (vital ? 0.3F : 0.55F)) health.setLimbFracture(limb, Math.max(health.getLimbFracture(limb), 65));
            else if (!vital && random.nextFloat() < 0.4F) health.setLimbDislocation(limb, Math.max(health.getLimbDislocated(limb), 60));
        }
        health.setInternalBleeding(health.getInternalBleeding() + health.getMAX_BLEED_RATE() * 0.12F);
        crack(player);
        spray(player, 8);
        health.setBrainHealth(Math.max(25, health.getBrainHealth() - 5));
        if (count >= 4 || random.nextInt(6) < count) {
            ((Mind) health).injuryAdaptation$knockOut();
            health.setContiousness(0);
            KNOCKED_OUT.put(player, player.tickCount + OUT_FOR);
        } else {
            health.setContiousness(Math.max(12, health.getContiousness() - 18));
        }
        health.isReducedDirty = true;
        return health.getContiousness() <= 10;
    }

    private static void behead(ServerPlayer player) {
        BEHEADED.add(player);
        Ragdolls.dropHead(player);
        spray(player, 60);
        player.level().playSound(null, player.blockPosition(), ModSounds.AMPUTATION.get(), player.getSoundSource(), 1.3F, 0.8F);
    }

    private static void wound(PlayerHealthData health, Limb limb, float skin, float muscle, float bleeding) {
        health.setLimbSkinHealth(limb, Math.max(0, health.getLimbSkinHealth(limb) - skin));
        health.setLimbMuscleHealth(limb, Math.max(0, health.getLimbMuscleHealth(limb) - muscle));
        health.setLimbBleedRate(limb, health.getLimbBleedRate(limb) + health.getMAX_BLEED_RATE() * bleeding);
    }

    /** Nobody sleeps through this. */
    private static void shock(ServerPlayer player, PlayerHealthData health, float adrenaline) {
        health.setAdrenaline(Math.max(health.getAdrenaline(), Mth.clamp(adrenaline, 0, 120)));
        health.isReducedDirty = true;
        player.indicateDamage(0, 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, player.getSoundSource(), 1, 0.85F + player.getRandom().nextFloat() * 0.2F);
    }

    private static void crack(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), ModSounds.BROKEN_BONE.get(), player.getSoundSource(), 1, 1);
    }

    private static void spray(ServerPlayer player, int amount) {
        player.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                player.getX(), player.getY() + 1.1, player.getZ(), amount, 0.25, 0.3, 0.25, 0.1);
    }
}
