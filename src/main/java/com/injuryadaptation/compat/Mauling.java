package com.injuryadaptation.compat;

import com.injuryadaptation.mind.Mind;
import com.injuryadaptation.prosthetic.Prosthetics;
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
import net.minecraft.world.phys.Vec3;

/**
 * What Deeperslate's Reacher does to the body it holds. The injuries hurt as much as they always do; nothing here
 * adds pain. That mod finds these methods by name, so they must keep their shape.
 */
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
    private static final net.minecraft.resources.ResourceLocation REACHER = new net.minecraft.resources.ResourceLocation("deeperslate", "reacher");
    private static final int OUT_FOR = 20 * 25;

    private record Artery(Limb stump, float perTick) {}

    private static final Map<PlayerHealthData, Artery> ARTERIES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Player, Integer> KNOCKED_OUT = new WeakHashMap<>();
    private static final Set<Player> BEHEADED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private Mauling() {}

    public static boolean isBeheaded(Player player) {
        return BEHEADED.contains(player) && player.isDeadOrDying();
    }

    /** What the server says about it, for the bodies that are drawn here. */
    public static void showBeheaded(Player player, boolean gone) {
        if (gone) BEHEADED.add(player);
        else BEHEADED.remove(player);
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
            // Well below 4: each time it rises past that, Prototype: Pain closes every screen, even the chat.
            health.setContiousness(Math.min(health.getContiousness(), 2));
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

    /** Claws, teeth and weight, all at once: one severe injury, and nobody can tell which. */
    public static boolean maul(ServerPlayer player) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return false;
        RandomSource random = player.getRandom();
        Limb[] all = Limb.values();
        Limb limb = all[random.nextInt(all.length)];
        while (health.isAmputated(limb)) limb = random.nextInt(3) == 0 ? Limb.CHEST : all[random.nextInt(all.length)];
        if (Prosthetics.wear(player, limb, 30)) {
            shock(player, health, 60);
            return true;
        }
        boolean vital = limb == Limb.HEAD || limb == Limb.CHEST;
        int drops = 14;
        switch (random.nextInt(9)) {
            case 0, 1 -> {
                // Laid open to the bone
                wound(health, limb, 55, vital ? 22 : 45, 0.75F);
                drops = 30;
            }
            case 2, 3 -> {
                wound(health, limb, 15, vital ? 14 : 30, 0.2F);
                health.setLimbFracture(limb, Math.max(health.getLimbFracture(limb), 70 + random.nextInt(30)));
                crack(player);
            }
            case 4 -> {
                wound(health, limb, 12, vital ? 10 : 26, 0.15F);
                health.setLimbDislocation(limb, Math.max(health.getLimbDislocated(limb), 65 + random.nextInt(35)));
                crack(player);
            }
            case 5 -> {
                // Ribs, and what is behind them
                wound(health, Limb.CHEST, 25, 20, 0.3F);
                health.setLimbFracture(Limb.CHEST, Math.max(health.getLimbFracture(Limb.CHEST), 65));
                health.setInternalBleeding(health.getInternalBleeding() + health.getMAX_BLEED_RATE() * 0.35F);
                crack(player);
            }
            case 6 -> {
                wound(health, Limb.HEAD, 35, 14, 0.45F);
                health.setBrainHealth(Math.max(25, health.getBrainHealth() - 8));
                health.setContiousness(Math.max(14, health.getContiousness() - 25));
                if (random.nextInt(3) == 0) {
                    if (random.nextBoolean()) health.setLeftEyeBlind(true);
                    else health.setRightEyeBlind(true);
                }
            }
            case 7 -> {
                // Through an artery
                wound(health, limb, 30, vital ? 10 : 20, 0.6F);
                open(health, limb, JAW * 0.8F);
                drops = 40;
            }
            default -> {
                Limb torn = LIMBS[random.nextInt(LIMBS.length)];
                if (random.nextInt(3) != 0 || health.isAmputated(torn) || !Prosthetics.covering(player, torn).isEmpty()) {
                    // Several shallow ones instead
                    for (Limb other : all) if (!health.isAmputated(other) && random.nextInt(3) == 0) wound(health, other, 22, 12, 0.2F);
                } else {
                    Amputation.tearOff(player, health, torn, GUSHING);
                    open(health, Limb.CHEST, ARTERY);
                    drops = 40;
                }
            }
        }
        shock(player, health, 95);
        spray(player, drops);
        return true;
    }

    public static boolean isHeld(Player player) {
        return player.getVehicle() != null && REACHER.equals(net.minecraft.world.entity.EntityType.getKey(player.getVehicle().getType()));
    }

    /** Every tick while something holds them: nobody is a ragdoll in its grip. */
    public static void hold(ServerPlayer player) {
        Ragdolls.standUp(player);
    }

    public static boolean fling(ServerPlayer player, Vec3 flight) {
        return Ragdolls.fling(player, flight, 45);
    }

    private static void behead(ServerPlayer player) {
        BEHEADED.add(player);
        Ragdolls.dropHead(player);
        spray(player, 120);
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
