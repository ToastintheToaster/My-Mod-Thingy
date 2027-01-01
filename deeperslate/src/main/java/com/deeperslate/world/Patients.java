package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** The sick in the field hospital. The cold kept them, and they lie still until someone walks past too loudly. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Patients {
    private static final String BED = "DeeperslateBed";
    private static final double WAKES_WITHIN = 4.5;

    private Patients() {}

    static void putToBed(Mob mob, BlockPos bed) {
        mob.getPersistentData().putLong(BED, bed.asLong());
        if (mob instanceof Zombie zombie) zombie.setBaby(false);
        mob.stopRiding();
        mob.setNoAi(true);
        mob.setSilent(true);
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie.level().isClientSide || !zombie.getPersistentData().contains(BED)) return;
        // Lying down has to wait until the world around it is there.
        if (!zombie.isSleeping()) {
            BlockPos bed = BlockPos.of(zombie.getPersistentData().getLong(BED));
            if (zombie.tickCount < 5) return;
            if (!(zombie.level().getBlockState(bed).getBlock() instanceof BedBlock) || zombie.tickCount > 40) {
                wake(zombie, null);
                return;
            }
            zombie.startSleeping(bed);
            return;
        }
        if (zombie.hurtTime > 0) {
            wake(zombie, zombie.getLastHurtByMob());
            return;
        }
        if (zombie.tickCount % 10 != 0) return;
        for (Player player : zombie.level().players()) {
            if (player.isSpectator() || player.isCreative() || player.isCrouching() || !player.closerThan(zombie, WAKES_WITHIN)) continue;
            // Not at once: a moment to realise.
            if (zombie.getRandom().nextInt(4) == 0) wake(zombie, player);
            return;
        }
    }

    private static void wake(Zombie zombie, @Nullable LivingEntity target) {
        zombie.getPersistentData().remove(BED);
        if (zombie.isSleeping()) zombie.stopSleeping();
        zombie.setNoAi(false);
        zombie.setSilent(false);
        if (target == null) return;
        zombie.setTarget(target);
        zombie.playAmbientSound();
    }
}
