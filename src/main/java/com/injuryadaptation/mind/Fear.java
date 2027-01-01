package com.injuryadaptation.mind;

import com.injuryadaptation.Config;
import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.fnp.MobGun;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Enemies frighten: many of them nearby, or ones that could do terrible things. Drugs, adrenaline and a failing body dull it. */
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

    /** Monsters that cause panic all by themselves. Packs can add more. */
    private static final TagKey<EntityType<?>> TERRIFYING = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(InjuryAdaptation.MOD_ID, "terrifying"));
    private static final double SIGHT = 16;
    private static final double TERROR_FELT = 32;
    private static final float EACH = 8;
    private static final float EACH_HUNTER = 13;
    private static final float ORDINARY_HARM = 4;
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

    /** Once a second. */
    public static void tick(ServerPlayer player) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        if (player.isCreative() || player.isSpectator() || Config.FEAR.get() <= 0) {
            ((Mind) health).injuryAdaptation$setFear(0);
            return;
        }
        float nerve = nerve(health);
        Dangers dangers = dangers(player);
        // Nothing but sleep helps against the worst ones.
        float steeled = PainBridge.isUnconscious(player) ? nerve : Math.max(nerve, 0.85F);
        float target = Mth.clamp((dangers.ordinary * nerve + dangers.terror * steeled) * Config.FEAR.get().floatValue(), 0, 100);
        float fear = of(health);
        // Nobody stays frightened while out cold.
        float falls = PainBridge.isUnconscious(player) ? 25 : FALLS + (1 - nerve) * 5;
        fear = fear < target ? Math.min(target, fear + Math.max(RISES, (target - fear) * 0.45F)) : Math.max(target, fear - falls);
        ((Mind) health).injuryAdaptation$setFear(fear);

        Stage stage = stage(health);
        if (stage.ordinal() < Stage.PANICKED.ordinal()) return;
        boolean worst = stage == Stage.TERRIFIED;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, worst ? 1 : 0, true, false, false));
        health.setAdrenaline(Math.max(health.getAdrenaline(), worst ? 30 : 22));
    }

    private record Dangers(float ordinary, float terror) {}

    /** Only two things count: how many enemies are close, and how much damage they could do. */
    private static Dangers dangers(ServerPlayer player) {
        float crowd = 0;
        float threat = 0;
        float worst = 0;
        for (LivingEntity near : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(TERROR_FELT), e -> isEnemy(player, e))) {
            double distance = near.distanceTo(player);
            if (near.getType().is(TERRIFYING)) {
                // Felt through walls up close, and never gotten used to.
                if (distance < SIGHT || player.hasLineOfSight(near)) worst = Math.max(worst, 100 - 45 * (float) (distance / TERROR_FELT));
                if (near == player.getVehicle()) worst = 100;
                continue;
            }
            if (distance > SIGHT || distance > 5 && !player.hasLineOfSight(near)) continue;
            float close = 1 - 0.6F * (float) (distance / SIGHT);
            boolean hunting = near instanceof Mob mob && mob.getTarget() == player;
            crowd += (hunting ? EACH_HUNTER : EACH) * close;
            threat += Math.max(0, harm(near) - ORDINARY_HARM) * 2.2F * close;
        }
        return new Dangers(Math.min(90, crowd) + Math.min(80, threat), worst);
    }

    private static boolean isEnemy(ServerPlayer player, LivingEntity entity) {
        if (!(entity instanceof Enemy) || !entity.isAlive() || entity.isSleeping()) return false;
        // Endermen and piglins are only enemies once they are angry.
        return !(entity instanceof NeutralMob) || entity instanceof Spider || entity instanceof Mob mob && mob.getTarget() == player;
    }

    /** About what one attack of it does to someone without armor. */
    private static float harm(LivingEntity entity) {
        if (entity instanceof Creeper creeper) return creeper.isPowered() ? 40 : 18;
        float melee = entity.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 0 : (float) entity.getAttributeValue(Attributes.ATTACK_DAMAGE);
        MobGun gun = MobGun.of(entity.getMainHandItem());
        float shot = gun != null ? 16 : entity.getMainHandItem().getItem() instanceof ProjectileWeaponItem ? 6 : 0;
        return Math.max(melee, shot);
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
