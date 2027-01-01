package com.injuryadaptation.zombie;

import com.injuryadaptation.Config;
import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.Registry;
import com.injuryadaptation.compat.Ragdolls;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Zombies limp on injured legs, and crawl once both are gone. Crawlers hold on to whoever they reach. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID)
public final class ZombieLegs {
    public static final int LIMPS_LEFT = 1;
    public static final int LIMPS_RIGHT = 2;
    public static final int LOST_LEFT = 4;
    public static final int LOST_RIGHT = 8;
    public static final int LOST_BOTH = LOST_LEFT | LOST_RIGHT;

    /** Implemented on Zombie. */
    public interface Holder {
        int injuryAdaptation$legs();

        void injuryAdaptation$setLegs(int legs);
    }

    private static final String TAG = "InjuryAdaptationLegs";
    private static final UUID SLOW = UUID.fromString("7f0e1ab4-52f0-4d0c-9d0c-3b6ed1a6b2c1");
    private static final UUID HELD = UUID.fromString("f2c62f0e-9a5f-44d6-8f0a-6d6c1f7a9e02");
    /** Legs reach up to here, as a share of the height. */
    private static final double LEGS = 0.43;
    private static final double REACH = 0.3;
    private static final int HOLDS_FOR = 150;
    private static final int GRABS_AGAIN = 70;

    /** One pair of arms around one player's legs. Server side. */
    private static final class Grip {
        final ServerPlayer player;
        final double angle;
        int time;

        Grip(ServerPlayer player, double angle) {
            this.player = player;
            this.angle = angle;
        }
    }

    private static final Map<Zombie, Grip> GRIPS = new WeakHashMap<>();
    private static final Map<Zombie, Integer> TIRED = new WeakHashMap<>();

    private ZombieLegs() {}

    public static int of(@Nullable Entity entity) {
        return entity instanceof Holder holder ? holder.injuryAdaptation$legs() : 0;
    }

    public static boolean isCrawling(@Nullable Entity entity) {
        return (of(entity) & LOST_BOTH) == LOST_BOTH;
    }

    public static boolean isHolding(Zombie zombie) {
        return GRIPS.containsKey(zombie);
    }

    /** Server side: changes the legs and everything that depends on them. */
    public static void set(Zombie zombie, int legs) {
        ((Holder) zombie).injuryAdaptation$setLegs(legs);
        zombie.getPersistentData().putByte(TAG, (byte) legs);
        slowDown(zombie, legs);
        zombie.refreshDimensions();
        Network.sendLegs(zombie, legs);
    }

    /** Client side. */
    public static void show(Entity entity, int legs) {
        if (!(entity instanceof Holder holder)) return;
        holder.injuryAdaptation$setLegs(legs);
        entity.refreshDimensions();
    }

    private static void slowDown(Zombie zombie, int legs) {
        AttributeInstance speed = zombie.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW);
        int lost = Integer.bitCount(legs & LOST_BOTH);
        int limps = Integer.bitCount(legs & (LIMPS_LEFT | LIMPS_RIGHT));
        double less = lost == 2 ? 0.5 : lost == 1 ? 0.42 : limps == 2 ? 0.36 : limps == 1 ? 0.25 : 0;
        if (less > 0) speed.addTransientModifier(new AttributeModifier(SLOW, "Injured legs", -less, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    // ---- getting hurt ----

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie.level().isClientSide || event.getAmount() <= 0) return;
        float damage = event.getAmount();
        RandomSource random = zombie.getRandom();
        if (isHolding(zombie) && random.nextFloat() < 0.35F + damage * 0.08F) letGo(zombie);
        if (!Config.ZOMBIE_LEGS.get() || isCrawling(zombie)) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            for (boolean right : new boolean[] {false, true}) if (random.nextFloat() < 0.08F + damage * 0.015F) lose(zombie, right);
            return;
        }
        Vec3 hit = hitPoint(zombie, source);
        if (hit == null || hit.y - zombie.getY() > zombie.getBbHeight() * LEGS) return;
        double yaw = Math.toRadians(zombie.yBodyRot);
        double side = (hit.x - zombie.getX()) * -Math.cos(yaw) + (hit.z - zombie.getZ()) * -Math.sin(yaw);
        boolean right = Math.abs(side) < 0.04 ? random.nextBoolean() : side > 0;
        hitLeg(zombie, right, damage);
    }

    /** A low chance that grows with the damage: first it limps, then the leg comes off. */
    public static void hitLeg(Zombie zombie, boolean right, float damage) {
        int legs = of(zombie);
        if ((legs & (right ? LOST_RIGHT : LOST_LEFT)) != 0) right = !right;
        boolean limps = (legs & (right ? LIMPS_RIGHT : LIMPS_LEFT)) != 0;
        float luck = zombie.getRandom().nextFloat();
        float chance = Config.ZOMBIE_LEG_CHANCE.get().floatValue() * (0.04F + damage * 0.028F);
        if (limps ? luck < chance * 1.15F : damage > 11 && luck < chance * 0.3F) {
            lose(zombie, right);
        } else if (!limps && luck < chance) {
            set(zombie, legs | (right ? LIMPS_RIGHT : LIMPS_LEFT));
            bleed(zombie, right, 14);
            sound(zombie, ModSounds.BROKEN_BONE.get(), 0.9F);
        }
    }

    public static void lose(Zombie zombie, boolean right) {
        int legs = of(zombie);
        int lost = right ? LOST_RIGHT : LOST_LEFT;
        if ((legs & lost) != 0) return;
        Ragdolls.dropLeg(zombie, right);
        set(zombie, (legs | lost) & ~(right ? LIMPS_RIGHT : LIMPS_LEFT));
        bleed(zombie, right, 45);
        sound(zombie, ModSounds.AMPUTATION.get(), 0.8F);
    }

    private static void sound(Zombie zombie, net.minecraft.sounds.SoundEvent sound, float volume) {
        zombie.level().playSound(null, zombie.blockPosition(), sound, zombie.getSoundSource(), volume, 0.9F);
    }

    private static void bleed(Zombie zombie, boolean right, int drops) {
        double yaw = Math.toRadians(zombie.yBodyRot);
        double out = right ? 0.14 : -0.14;
        ((ServerLevel) zombie.level()).sendParticles(Registry.BLOOD_DROP.get(), zombie.getX() - Math.cos(yaw) * out, zombie.getY() + 0.5,
                zombie.getZ() - Math.sin(yaw) * out, drops, 0.1, 0.18, 0.1, 0.02);
    }

    /** Where a blow or a projectile landed, or null if that can't be told. */
    @Nullable
    private static Vec3 hitPoint(Zombie zombie, DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct == null) return null;
        AABB box = zombie.getBoundingBox();
        if (direct instanceof Projectile) {
            Vec3 way = direct.getDeltaMovement();
            Vec3 from = direct.position().subtract(way.scale(0.5));
            return box.inflate(0.3).clip(from, from.add(way.scale(2))).orElse(direct.position());
        }
        if (direct != source.getEntity() || !(direct instanceof LivingEntity attacker)) return null;
        Vec3 eyes = attacker.getEyePosition();
        return box.inflate(0.1).clip(eyes, eyes.add(attacker.getLookAngle().scale(7))).orElse(null);
    }

    // ---- existing ----

    @SubscribeEvent
    public static void onSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie instanceof ZombifiedPiglin) return;
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION && type != MobSpawnType.SPAWNER) return;
        // Applied when it joins the world.
        if (zombie.getRandom().nextDouble() < Config.CRAWLER_CHANCE.get()) zombie.getPersistentData().putByte(TAG, (byte) LOST_BOTH);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Zombie zombie)) return;
        int legs = zombie.getPersistentData().getByte(TAG);
        if (legs != 0) {
            if ((legs & LOST_BOTH) == LOST_BOTH && zombie.isBaby()) zombie.setBaby(false);
            set(zombie, legs);
        }
        if (!(zombie instanceof ZombifiedPiglin)) {
            zombie.goalSelector.addGoal(1, new BreakInGoal(zombie));
            zombie.goalSelector.addGoal(1, new BreakInGoal.ToWindow(zombie));
        }
    }

    @SubscribeEvent
    public static void onConvert(LivingConversionEvent.Post event) {
        if (event.getOutcome() instanceof Zombie zombie && of(event.getEntity()) != 0) set(zombie, of(event.getEntity()));
    }

    @SubscribeEvent
    public static void onTracked(PlayerEvent.StartTracking event) {
        int legs = of(event.getTarget());
        if (legs != 0 && event.getEntity() instanceof ServerPlayer player) Network.sendLegsTo(player, event.getTarget(), legs);
    }

    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (!isCrawling(event.getEntity())) return;
        event.setNewSize(EntityDimensions.scalable(0.7F, 0.6F));
        event.setNewEyeHeight(0.42F);
    }

    // ---- crawling ----

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        LivingEntity entity = event.getEntity();
        Vec3 speed = entity.getDeltaMovement();
        if (isCrawling(entity)) {
            entity.setDeltaMovement(speed.x, 0, speed.z);
        } else if (entity instanceof Player && isHeld(entity)) {
            entity.setDeltaMovement(speed.x * 0.4, speed.y * 0.45, speed.z * 0.4);
        }
    }

    /** Known on both sides, since attributes are. */
    public static boolean isHeld(LivingEntity player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.getModifier(HELD) != null;
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie.level().isClientSide || !isCrawling(zombie) || !zombie.isAlive()) return;
        Grip grip = GRIPS.get(zombie);
        if (grip != null) {
            holdOn(zombie, grip);
            return;
        }
        climb(zombie);
        LivingEntity target = zombie.getTarget();
        if (!(target instanceof ServerPlayer player) || zombie.isNoAi() || zombie.tickCount < TIRED.getOrDefault(zombie, 0)) return;
        if (!canHold(zombie, player) || !zombie.getBoundingBox().inflate(REACH, 0.2, REACH).intersects(player.getBoundingBox())) return;
        grab(zombie, player);
    }

    /** Whoever gets bitten is within reach of the hands as well. */
    @SubscribeEvent
    public static void onBite(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getDirectEntity() instanceof Zombie zombie) || !isCrawling(zombie)) return;
        if (GRIPS.containsKey(zombie) || zombie.tickCount < TIRED.getOrDefault(zombie, 0) || !canHold(zombie, player)) return;
        grab(zombie, player);
    }

    /** A bite in the ankle pushes nobody away. */
    @SubscribeEvent
    public static void onKnockBack(net.minecraftforge.event.entity.living.LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        LivingEntity by = player.getLastHurtByMob();
        if (by != null && isCrawling(by) && player.getLastHurtByMobTimestamp() == player.tickCount) event.setCanceled(true);
    }

    private static void grab(Zombie zombie, ServerPlayer player) {
        GRIPS.put(zombie, new Grip(player, Mth.atan2(zombie.getZ() - player.getZ(), zombie.getX() - player.getX())));
        sound(zombie, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.25F);
        player.displayClientMessage(Component.translatable("message.injury_adaptation.crawler.holds"), true);
    }

    private static boolean canHold(Zombie zombie, ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && !player.isPassenger() && player.level() == zombie.level();
    }

    /** Dragged along at the player's feet. It bites by itself, like any zombie next to someone. */
    private static void holdOn(Zombie zombie, Grip grip) {
        ServerPlayer player = grip.player;
        if (!canHold(zombie, player) || ++grip.time > HOLDS_FOR || zombie.distanceToSqr(player) > 9) {
            letGo(zombie);
            return;
        }
        double away = 0.62;
        Vec3 spot = new Vec3(player.getX() + Math.cos(grip.angle) * away, player.getY(), player.getZ() + Math.sin(grip.angle) * away);
        zombie.getNavigation().stop();
        zombie.setDeltaMovement(Vec3.ZERO);
        Vec3 way = spot.subtract(zombie.position());
        if (way.lengthSqr() > 1.0E-3) {
            if (way.length() > 0.5) way = way.normalize().scale(0.5);
            if (zombie.level().noCollision(zombie, zombie.getBoundingBox().move(way).deflate(0.02))) zombie.setPos(zombie.position().add(way));
        }
        float yaw = (float) Math.toDegrees(Mth.atan2(player.getZ() - zombie.getZ(), player.getX() - zombie.getX())) - 90;
        zombie.setYRot(yaw);
        zombie.yBodyRot = zombie.yHeadRot = yaw;
    }

    private static void letGo(Zombie zombie) {
        if (GRIPS.remove(zombie) != null) TIRED.put(zombie, zombie.tickCount + GRABS_AGAIN);
    }

    /** No jumping without legs: hand over hand up a single block. */
    private static void climb(Zombie zombie) {
        if (!zombie.horizontalCollision || zombie.isInWater() || zombie.getNavigation().isDone() && zombie.getTarget() == null) return;
        Vec3 ahead = Vec3.directionFromRotation(0, zombie.yBodyRot).scale(0.55);
        double feet = Math.floor(zombie.getY() + 0.05);
        BlockPos wall = BlockPos.containing(zombie.getX() + ahead.x, feet, zombie.getZ() + ahead.z);
        // Only if it can lie on top of it
        AABB top = zombie.getBoundingBox().move(ahead.x, feet + 1.02 - zombie.getY(), ahead.z);
        if (zombie.level().getBlockState(wall).getCollisionShape(zombie.level(), wall).isEmpty() && zombie.onGround()
                || !zombie.level().noCollision(zombie, top.deflate(0.05))) return;
        Vec3 speed = zombie.getDeltaMovement();
        zombie.setDeltaMovement(speed.x + ahead.x * 0.02, 0.085, speed.z + ahead.z * 0.02);
        zombie.resetFallDistance();
        if (zombie.tickCount % 9 == 0) sound(zombie, SoundEvents.ROOTED_DIRT_STEP, 0.5F);
    }

    /** Several of them hold better than one. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        int arms = 0;
        if (!GRIPS.isEmpty()) {
            GRIPS.entrySet().removeIf(grip -> !grip.getKey().isAlive() || grip.getKey().isRemoved() || grip.getValue().player.isRemoved());
            for (Grip grip : GRIPS.values()) if (grip.player == player) arms++;
        }
        AttributeModifier now = speed.getModifier(HELD);
        double less = arms == 0 ? 0 : -Math.min(0.9, 0.45 + 0.18 * arms);
        if (now == null ? less == 0 : now.getAmount() == less) return;
        speed.removeModifier(HELD);
        if (less != 0) speed.addTransientModifier(new AttributeModifier(HELD, "Held by the legs", less, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
}
