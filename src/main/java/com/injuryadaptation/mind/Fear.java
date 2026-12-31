package com.injuryadaptation.mind;

import com.injuryadaptation.Config;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.temperature.FrozenLayer;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.LightLayer;

/** Darkness, monsters, danger and pain frighten; drugs, adrenaline and a failing body dull it. */
public final class Fear {
    public enum Stage {
        CALM(0, 0), PARANOID(20, 10), SCARED(45, 25), PANICKED(70, 45), TERRIFIED(88, 70);

        private final float from;
        /** Extra heartbeats a minute. */
        public final int heartRate;

        Stage(float from, int heartRate) {
            this.from = from;
            this.heartRate = heartRate;
        }
    }

    private static final double SIGHT = 16;
    private static final float RISES = 4;
    private static final float FALLS = 1.6F;

    private Fear() {}

    public static float of(PlayerHealthData health) {
        return ((Mind) health).injuryAdaptation$fear();
    }

    public static Stage stage(PlayerHealthData health) {
        float fear = of(health);
        Stage now = Stage.CALM;
        for (Stage stage : Stage.values()) if (fear >= stage.from) now = stage;
        return now;
    }

    /** A sudden fright. */
    public static void startle(PlayerHealthData health, float amount) {
        float felt = amount * nerve(health) * Config.FEAR.get().floatValue();
        ((Mind) health).injuryAdaptation$setFear(Mth.clamp(of(health) + felt, 0, 100));
    }

    /** Once a second. */
    public static void tick(ServerPlayer player) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        if (player.isCreative() || player.isSpectator() || Config.FEAR.get() <= 0) {
            ((Mind) health).injuryAdaptation$setFear(0);
            return;
        }
        float nerve = nerve(health);
        float target = Mth.clamp(dangers(player, health) * nerve * Config.FEAR.get().floatValue(), 0, 100);
        float fear = of(health);
        // Nobody stays frightened while out cold.
        float falls = PainBridge.isUnconscious(player) ? 25 : FALLS + (1 - nerve) * 5;
        fear = fear < target ? Math.min(target, fear + RISES) : Math.max(target, fear - falls);
        ((Mind) health).injuryAdaptation$setFear(fear);

        Stage stage = stage(health);
        if (stage.ordinal() < Stage.PANICKED.ordinal()) return;
        boolean worst = stage == Stage.TERRIFIED;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, worst ? 1 : 0, true, false, false));
        health.setAdrenaline(Math.max(health.getAdrenaline(), worst ? 30 : 22));
    }

    private static float dangers(ServerPlayer player, PlayerHealthData health) {
        float fear = 0;
        var level = player.serverLevel();
        var eyes = player.blockPosition().above();
        boolean underground = level.getBrightness(LightLayer.SKY, eyes) == 0;
        int light = level.getMaxLocalRawBrightness(eyes);
        if (light < 5) fear += underground ? 22 : 12;
        if (underground && FrozenLayer.isDeep(player)) fear += 10;
        fear += FrozenLayer.dread(player) * 55;

        float monsters = 0;
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SIGHT),
                e -> e instanceof Enemy && e.isAlive() && player.hasLineOfSight(e))) {
            float close = 1 - Math.min(1, near.distanceTo(player) / (float) (SIGHT * 1.6));
            monsters += near instanceof Warden ? 80 : (near instanceof Mob mob && mob.getTarget() == player ? 26 : 12) * close;
        }
        fear += Math.min(75, monsters);
        // Seeing yourself bleed, until too much of it is gone to care.
        fear += Math.min(18, health.getCombinedBleed() * 20 * 60 * 25);
        fear += Math.min(12, (float) health.getTotalPain() * 0.2F);
        return fear;
    }

    /** How much gets through, 0 to 1. */
    private static float nerve(PlayerHealthData health) {
        float nerve = 1;
        nerve *= 1 - Mth.clamp(health.getNetOpiodids() / 60, 0, 0.95F);
        nerve *= 1 - Mth.clamp((health.getAdrenaline() - 30) / 120, 0, 0.7F);
        nerve *= Mth.clamp((health.getContiousness() - 10) / 50, 0, 1);
        nerve *= Mth.clamp((health.getBrainHealth() - 20) / 60, 0.1F, 1);
        nerve *= Mth.clamp((health.getOxygen() - 5) / 45, 0.2F, 1);
        nerve *= Mth.clamp((health.getBloodVolume() - 2) / 1.8F, 0.2F, 1);
        nerve *= 1 - Mth.clamp(health.getShock(), 0, 1) * 0.6F;
        return nerve;
    }
}
