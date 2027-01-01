package com.deeperslate.monster;

import com.deeperslate.Deeperslate;
import com.deeperslate.compat.Anatomy;
import com.deeperslate.hazard.Noise;
import com.deeperslate.world.Depths;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * A blind thing on six long legs. It climbs along floors, walls and ceilings, follows noise, and snatches people. Whoever it
 * holds loses a limb, or their face, gets beaten against the rock, hurled across the cave or carried off. From further away it charges, and mauls whoever it knocks down. Sneaking fools it; struggling,
 * hard hits and above all bullets make it let go.
 */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public class Reacher extends Monster {
    private enum State { LISTENING, HUNTING, REACHING, HOLDING, FLEEING, STAGGERED, CHARGING }

    /** What it does to the one it holds. */
    public enum Attack { DRAG, TEAR, CHEW, SMASH, CARRY, THROW, MAUL }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ATTACK = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> LIMB = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STAGE = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.BYTE);
    /** How far the next yank, bite or blow has come, 0 to 1. */
    private static final EntityDataAccessor<Float> WORK = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STRUGGLE = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.FLOAT);

    private static final double GRABS_WITHIN = 4.4;
    private static final int WIND_UP = 14;
    private static final int DRAGS_FIRST = 34;
    /** After this long it stops playing and goes for the head. */
    private static final int PATIENCE = 620;
    private static final int TEAR_TICKS = 62;
    private static final int CHEW_TICKS = 58;
    private static final int SMASH_TICKS = 24;
    private static final int CARRY_TICKS = 320;
    private static final int THROW_TICKS = 34;
    private static final double THROWN_AT = 1.1;
    private static final int MAUL_TICKS = 24;
    private static final int MAULS = 7;
    /** It rises and roars first. That is the moment to step aside or to raise a shield. */
    static final int CHARGE_WIND_UP = 20;
    private static final int CHARGE_TICKS = 30;
    private static final double CHARGE_SPEED = 0.78;
    private static final double CHARGES_FROM = 5.5;
    private static final double CHARGES_TO = 15;
    private static final int CHARGE_AGAIN = 260;
    private static final int BITES = 5;
    /** Presses of the jump key, if none of them were lost again in the meantime. */
    private static final float STRUGGLES = 30;
    private static final float TIRES = 0.085F;
    /** This much damage in total while holding someone makes it let go. */
    private static final float LETS_GO = 22;
    /** Point blank, nobody misses by much. */
    private static final float SHOT_COUNTS = 1.6F;
    private static final float WILD_SHOT = 0.3F;
    private static final float STAGGERS = 5;
    private static final int STEADY_FOR = 50;
    private static final int GRAB_AGAIN = 130;
    public static final byte YANKED = 70;
    public static final byte BITTEN = 71;
    public static final byte SLAMMED = 72;
    public static final byte MAULED = 73;
    private static final int LIES_FOR = 20 * 90;
    private static final double HOLD_ON = 2.9;
    private static final double CROWDED = 72;

    public static final ResourceKey<DamageType> HEAD_BITTEN_OFF = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Deeperslate.ID, "head_bitten_off"));

    /** The client's legs, see there. */
    private Legs legs;
    private int inState;
    private int grabCooldown;
    private int chargeCooldown = 60;
    private Vec3 charge = Vec3.ZERO;
    /** Who it threw, until they hit something. */
    @Nullable private LivingEntity thrown;
    private Vec3 thrownFrom = Vec3.ZERO;
    private double thrownSpeed;
    private int thrownFor;
    private float hurtWhileHolding;
    private int heldFor;
    private int lostLimbs;
    private int staggered;
    private int steady;
    /** Where it lives, and where it takes those who stop moving. */
    @Nullable private Vec3 home;
    @Nullable private Vec3 wall;
    /** Only for the client: what the last yank, bite or blow still does to the picture, 0 to 1. */
    public float jolt;
    public Carcass carcass;
    private int silence;
    @Nullable private Vec3 heard;
    @Nullable private Vec3 lair;
    private boolean hangingOn = true;

    public Reacher(EntityType<? extends Reacher> type, Level level) {
        super(type, level);
        moveControl = new Crawling(this);
        setNoGravity(true);
        xpReward = 30;
        setPathfindingMalus(BlockPathTypes.WATER, 4);
        setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 12);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, (byte) 0);
        entityData.define(ATTACK, (byte) 0);
        entityData.define(LIMB, (byte) 0);
        entityData.define(STAGE, (byte) 0);
        entityData.define(WORK, 0.0F);
        entityData.define(STRUGGLE, 0.0F);
    }

    private State state() {
        return State.values()[entityData.get(STATE)];
    }

    private void become(State state) {
        if (state() == state) return;
        entityData.set(STATE, (byte) state.ordinal());
        inState = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && level().isClientSide) inState = 0;
    }

    public boolean isHolding() {
        return state() == State.HOLDING;
    }

    public Attack attack() {
        return Attack.values()[entityData.get(ATTACK)];
    }

    /** Left arm, right arm, left leg, right leg. */
    public int limb() {
        return entityData.get(LIMB);
    }

    public int stage() {
        return entityData.get(STAGE);
    }

    public float work() {
        return entityData.get(WORK);
    }

    public boolean isStaggered() {
        return state() == State.STAGGERED;
    }

    /** 0 to 1, for the display of whoever is held. */
    public float struggled() {
        return Math.min(1, entityData.get(STRUGGLE) / STRUGGLES);
    }

    /** How hard it pulls right now: slowly more and more, then a yank. */
    public float pull() {
        float work = work();
        return attack() != Attack.TEAR ? 0 : work * work * 0.8F + jolt;
    }

    private void plan(Attack attack) {
        entityData.set(ATTACK, (byte) attack.ordinal());
        entityData.set(STAGE, (byte) 0);
        entityData.set(WORK, 0.0F);
    }

    /** The end of the limb it pulls at. The player faces it. */
    public static Vec3 limbEnd(Entity caught, Vec3 facing, int limb, float pull) {
        Vec3 left = new Vec3(facing.z, 0, -facing.x).scale(limb % 2 == 0 ? 1 : -1);
        boolean arm = limb < 2;
        double tall = caught.getBbHeight() / 1.8;
        return caught.position().add(0, (arm ? 1.36 + pull * 0.12 : 0.68) * tall, 0).add(left.scale(arm ? 0.36 : 0.14)).add(facing.scale((arm ? 0.66 : 0.72) + pull * 0.3));
    }

    public boolean isCharging() {
        return state() == State.CHARGING;
    }

    /** On the floor underneath it. */
    public boolean isMauling() {
        return isHolding() && attack() == Attack.MAUL;
    }

    public boolean isReaching() {
        return state() == State.REACHING;
    }

    public boolean isHunting() {
        return state() != State.LISTENING;
    }

    /** How long it has been raising its arms. */
    public int reachingFor() {
        return inState;
    }

    /** What its legs are fixed to. */
    public Vec3 centre() {
        return new Vec3(getX(), getY() + 0.62, getZ());
    }

    public Legs legs() {
        if (legs == null) legs = new Legs();
        return legs;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanFloat(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    /** Pulls itself along instead of walking, in any direction that has something to hold on to. */
    private static final class Crawling extends MoveControl {
        Crawling(Reacher reacher) {
            super(reacher);
        }

        @Override
        public void tick() {
            Vec3 now = mob.getDeltaMovement();
            if (operation != Operation.MOVE_TO) {
                mob.setDeltaMovement(now.scale(0.7));
                return;
            }
            operation = Operation.WAIT;
            // Its belly stays clear of the ground.
            Vec3 way = new Vec3(wantedX - mob.getX(), wantedY + 0.3 - mob.getY(), wantedZ - mob.getZ());
            double distance = way.length();
            if (distance < 0.1) return;
            double speed = Math.min(distance, speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            mob.setDeltaMovement(now.lerp(way.scale(speed / distance), 0.28));
            if (way.horizontalDistanceSqr() > 0.01) face(way);
        }

        void face(Vec3 way) {
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            mob.setYRot(rotlerp(mob.getYRot(), yaw, 16));
            mob.yBodyRot = mob.yHeadRot = mob.getYRot();
        }
    }

    private void face(Vec3 at) {
        ((Crawling) moveControl).face(at.subtract(position()));
    }

    @Override
    public void travel(Vec3 input) {
        if (!isControlledByLocalInstance()) return;
        Vec3 movement = getDeltaMovement();
        if (tickCount % 4 == 0) hangingOn = canHoldOn();
        // In the middle of a big cave there is nothing within reach, so it falls like anything else.
        if (isDeadOrDying()) hangingOn = false;
        if (!hangingOn) movement = movement.add(0, -0.08, 0);
        setDeltaMovement(movement);
        move(MoverType.SELF, movement);
        setDeltaMovement(getDeltaMovement().multiply(0.86, hangingOn ? 0.86 : 0.98, 0.86));
    }

    private boolean canHoldOn() {
        Vec3 centre = centre();
        for (int i = 0; i < 14; i++) {
            double angle = i * Math.PI / 4;
            Vec3 way = i < 8 ? new Vec3(Math.cos(angle), 0, Math.sin(angle)) : i == 8 ? new Vec3(0, -1, 0) : i == 9 ? new Vec3(0, 1, 0)
                    : new Vec3(Math.cos(angle * 2) * 0.7, -0.7, Math.sin(angle * 2) * 0.7);
            if (level().clip(new ClipContext(centre, centre.add(way.scale(HOLD_ON)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK) return true;
        }
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 slowed) {
        // At home in its webs
        if (!state.is(net.minecraft.world.level.block.Blocks.COBWEB)) super.makeStuckInBlock(state, slowed);
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        inState++;
        if (!level().isClientSide) return;
        jolt *= 0.72F;
        if (isDeadOrDying()) {
            if (carcass == null) carcass = new Carcass(this, legs());
            carcass.tick(this);
        } else {
            legs().tick(this);
        }
    }

    /** How far away it hears someone right now. */
    public static double noise(LivingEntity entity) {
        if (Noise.isRunning(entity)) return 28;
        if (entity instanceof Player player && player.swinging) return 22;
        boolean moving = Noise.isMoving(entity);
        if (entity.isCrouching()) return moving ? 3 : 2;
        return moving ? 14 : 4;
    }

    private boolean isPrey(@Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && canAttack(living) && !Anatomy.isOut(living)
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator())) && level().getDifficulty() != Difficulty.PEACEFUL;
    }

    private void listen() {
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        for (Player player : level().players()) {
            if (!isPrey(player)) continue;
            double distance = player.distanceTo(this);
            double heardFrom = noise(player);
            if (distance > heardFrom || distance >= least) continue;
            // Rock swallows most of it.
            if (distance > heardFrom * 0.55 && !hasLineOfSight(player)) continue;
            best = player;
            least = distance;
        }
        if (best == null) return;
        heard = best.position();
        silence = 0;
        if (getTarget() != best) setTarget(best);
    }

    /** Something loud happened there. */
    public void alert(LivingEntity noisy) {
        if (!isPrey(noisy) || isHolding()) return;
        heard = noisy.position();
        silence = 0;
        setTarget(noisy);
        if (state() == State.LISTENING) startHunting();
    }

    private void startHunting() {
        become(State.HUNTING);
        // Like a spider that is far too big
        playSound(SoundEvents.SPIDER_HURT, 2.2F, 0.5F + random.nextFloat() * 0.1F);
        playSound(SoundEvents.RAVAGER_AMBIENT, 1.4F, 1.25F + random.nextFloat() * 0.15F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (grabCooldown > 0) grabCooldown--;
        if (steady > 0) steady--;
        if (chargeCooldown > 0) chargeCooldown--;
        if (thrown != null) watchThrown();
        if (home == null) home = position();
        if (isHolding() != isVehicle()) {
            if (isHolding()) become(State.FLEEING);
            else ejectPassengers();
        }
        switch (state()) {
            case LISTENING -> wander();
            case HUNTING -> hunt();
            case REACHING -> reach();
            case HOLDING -> drag();
            case FLEEING -> flee();
            case STAGGERED -> stagger();
            case CHARGING -> charge();
        }
    }

    private void wander() {
        if (tickCount % 5 == 0) listen();
        if (isPrey(getTarget())) {
            startHunting();
            return;
        }
        if (navigation.isDone() && random.nextInt(50) == 0) crawlTo(somewhere(9), 0.45);
    }

    private void hunt() {
        if (tickCount % 3 == 0) listen();
        LivingEntity target = getTarget();
        silence++;
        if (!isPrey(target) || heard == null || silence > 160) {
            setTarget(null);
            heard = null;
            become(State.LISTENING);
            return;
        }
        double distance = target.distanceTo(this);
        // Up close it can feel someone move, unless they keep still and low.
        if (distance < GRABS_WITHIN && grabCooldown == 0 && (silence < 20 || noise(target) > distance) && hasLineOfSight(target)) {
            navigation.stop();
            become(State.REACHING);
            playSound(SoundEvents.SPIDER_AMBIENT, 1.8F, 0.5F);
            return;
        }
        if (chargeCooldown == 0 && grabCooldown < 60 && distance > CHARGES_FROM && distance < CHARGES_TO && silence < 15 && random.nextInt(12) == 0 && canCharge(target)) {
            navigation.stop();
            chargeCooldown = CHARGE_AGAIN;
            become(State.CHARGING);
            playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 1.1F);
            return;
        }
        if (distance < 2 && grabCooldown > 0 && tickCount % 16 == 0 && silence < 20) doHurtTarget(target);
        if (tickCount % 8 == 0 || navigation.isDone()) {
            // Circling while it can't grab yet keeps it from standing still in front of its prey.
            Vec3 to = grabCooldown > 30 ? somewhere(6) : heard;
            crawlTo(to, distance > 12 ? 1.15 : 1);
        }
        if (silence > 20 && position().distanceToSqr(heard) < 4) heard = somewhere(7);
    }

    private void reach() {
        LivingEntity target = getTarget();
        if (!isPrey(target)) {
            become(State.LISTENING);
            return;
        }
        face(target.position());
        setDeltaMovement(getDeltaMovement().scale(0.6));
        if (inState < WIND_UP) return;
        boolean caught = target.distanceTo(this) < GRABS_WITHIN + 0.4 && hasLineOfSight(target) && !target.isPassenger() && !isBlocking(target);
        grabCooldown = GRAB_AGAIN;
        if (caught) {
            lair = farthest();
            if (take(target, Attack.DRAG)) {
                playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5F, 0.6F);
                playSound(SoundEvents.SPIDER_HURT, 1.3F, 0.55F);
                target.hurt(damageSources().mobAttack(this), 2);
                if (target instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("message.deeperslate.grabbed"), true);
                return;
            }
        } else if (isBlocking(target) && target.distanceTo(this) < GRABS_WITHIN) {
            playSound(SoundEvents.SHIELD_BLOCK, 1, 0.8F);
            if (target instanceof Player player) player.disableShield(true);
        }
        // A short pause after a miss is the moment to hit it or to run.
        grabCooldown = 45;
        become(State.HUNTING);
    }

    private boolean take(LivingEntity target, Attack attack) {
        entityData.set(STRUGGLE, 0.0F);
        hurtWhileHolding = heldFor = lostLimbs = 0;
        grabCooldown = GRAB_AGAIN;
        thrown = null;
        plan(attack);
        become(State.HOLDING);
        // Someone lying there limp is stood up again by being picked up.
        Anatomy.hold(target);
        if (target.startRiding(this, true)) return true;
        become(State.HUNTING);
        return false;
    }

    /** Only along open ground, at about the same height. */
    private boolean canCharge(LivingEntity target) {
        if (!hasLineOfSight(target) || target.isPassenger() || Math.abs(target.getY() - getY()) > 1.6) return false;
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
        int steps = (int) way.length();
        for (int i = 1; i < steps; i++) {
            if (!level().noCollision(this, getBoundingBox().move(way.scale(i / (double) steps)).deflate(0.15))) return false;
        }
        return true;
    }

    /** Straight at them. It can hardly turn while it runs, so stepping aside makes it miss, and a wall behind stops it hard. */
    private void charge() {
        LivingEntity target = getTarget();
        if (!isPrey(target)) {
            become(State.LISTENING);
            return;
        }
        if (inState < CHARGE_WIND_UP) {
            face(target.position());
            setDeltaMovement(getDeltaMovement().scale(0.5));
            charge = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            return;
        }
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
        if (way.lengthSqr() > 4 && way.normalize().dot(charge) > 0.5) charge = charge.lerp(way.normalize(), 0.06).normalize();
        face(position().add(charge));
        double down = Mth.clamp(target.getY() + 0.25 - getY(), -0.3, 0.3);
        setDeltaMovement(charge.scale(CHARGE_SPEED).add(0, down, 0));
        if (inState % 4 == 0) playSound(SoundEvents.RAVAGER_STEP, 1.2F, 1.2F);
        if (target.getBoundingBox().inflate(0.55).intersects(getBoundingBox())) {
            pin(target);
        } else if (horizontalCollision && inState > CHARGE_WIND_UP + 2) {
            level().broadcastEntityEvent(this, SLAMMED);
            playSound(SoundEvents.ANVIL_LAND, 0.3F, 0.5F);
            playSound(SoundEvents.DEEPSLATE_BREAK, 2, 0.6F);
            playSound(SoundEvents.SPIDER_HURT, 1.6F, 0.5F);
            reel(44, charge.scale(-0.4));
        } else if (inState > CHARGE_WIND_UP + CHARGE_TICKS) {
            become(State.HUNTING);
        }
    }

    private void pin(LivingEntity target) {
        if (isBlocking(target)) {
            playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6F);
            if (target instanceof Player player) player.disableShield(true);
            target.knockback(1.2, -charge.x, -charge.z);
            target.hurtMarked = true;
            reel(36, charge.scale(-0.6));
            return;
        }
        if (target.isPassenger() || !take(target, Attack.MAUL)) {
            become(State.HUNTING);
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        level().broadcastEntityEvent(this, SLAMMED);
        playSound(SoundEvents.PLAYER_BIG_FALL, 1.5F, 0.7F);
        playSound(SoundEvents.SPIDER_HURT, 1.6F, 0.5F);
        plainDamage(target, 3);
        if (target instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("message.deeperslate.pinned"), true);
    }

    private boolean isBlocking(LivingEntity target) {
        return target.isBlocking() && target.getLookAngle().dot(position().subtract(target.position()).normalize()) > 0.2;
    }

    private void drag() {
        Entity caught = getFirstPassenger();
        if (!(caught instanceof LivingEntity living) || !living.isAlive()) {
            letGo(0, false);
            return;
        }
        heldFor++;
        entityData.set(STRUGGLE, Math.max(0, entityData.get(STRUGGLE) - TIRES));
        Attack attack = attack();
        Anatomy.hold(living);
        // Someone who has stopped moving is no fun any more.
        if (attack != Attack.CARRY && attack != Attack.DRAG && Anatomy.isOut(living)) {
            plan(Attack.CARRY);
            heldFor = 0;
            lair = home != null && home.distanceToSqr(position()) > 64 && home.distanceToSqr(position()) < 72 * 72 ? home : farthest();
            return;
        }
        switch (attack) {
            case DRAG -> {
                if (lair != null && (inState % 10 == 1 || navigation.isDone())) crawlTo(lair, 0.7);
                if (heldFor >= DRAGS_FIRST) choose(living);
            }
            case TEAR -> {
                hangStill();
                if (!works(TEAR_TICKS)) return;
                yank(living);
            }
            case CHEW -> {
                hangStill();
                if (!works(CHEW_TICKS)) return;
                chew(living);
            }
            case SMASH -> smash(living);
            case THROW -> hurl(living);
            case MAUL -> maul(living);
            case CARRY -> {
                if (lair == null || position().distanceToSqr(lair) < 7 || heldFor > CARRY_TICKS) {
                    playSound(SoundEvents.SPIDER_AMBIENT, 1, 0.5F);
                    setTarget(null);
                    heard = null;
                    letGo(0, false);
                } else if (heldFor % 10 == 1 || navigation.isDone()) {
                    crawlTo(lair, 0.9);
                }
            }
        }
    }

    private void hangStill() {
        navigation.stop();
        setDeltaMovement(getDeltaMovement().scale(0.5));
        if (tickCount % 46 == 0) playSound(SoundEvents.SPIDER_AMBIENT, 1, 0.45F + random.nextFloat() * 0.15F);
    }

    /** Slower the harder the other one fights. True once it is done. */
    private boolean works(int ticks) {
        float work = work() + (1 - 0.5F * struggled()) / ticks;
        if (work < 1) {
            entityData.set(WORK, work);
            return false;
        }
        entityData.set(WORK, 0.0F);
        entityData.set(STAGE, (byte) (stage() + 1));
        return true;
    }

    private void choose(LivingEntity caught) {
        int limbs = Anatomy.limbs(caught);
        float luck = random.nextFloat();
        if (heldFor > PATIENCE || limbs == 0 || lostLimbs >= 2) plan(Attack.CHEW);
        else if (lostLimbs == 0 && luck < 0.2F && findWall()) plan(Attack.SMASH);
        else if (luck < 0.45F) plan(Attack.THROW);
        else if (luck < 0.65F) plan(Attack.CHEW);
        else takeLimb(limbs);
    }

    /** Swings them around, lets them fly and goes after them. */
    private void hurl(LivingEntity caught) {
        navigation.stop();
        setDeltaMovement(getDeltaMovement().scale(0.5));
        if (work() == 0) charge = widest();
        face(position().add(charge));
        if (work() > 0 && work() < 0.04F) playSound(SoundEvents.SPIDER_AMBIENT, 1.6F, 0.45F);
        float work = work() + 1.0F / THROW_TICKS;
        if (work < 1) {
            entityData.set(WORK, work);
            return;
        }
        Vec3 flight = charge.scale(THROWN_AT).add(0, 0.38, 0);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.6F);
        playSound(SoundEvents.SPIDER_HURT, 1.6F, 0.55F);
        letGo(0, false);
        caught.setDeltaMovement(Anatomy.fling(caught, flight) ? Vec3.ZERO : flight);
        caught.hurtMarked = true;
        thrown = caught;
        thrownFrom = caught.position();
        thrownSpeed = flight.horizontalDistance();
        thrownFor = 0;
        // While they are still getting up
        heard = caught.position().add(charge.scale(6));
        silence = 0;
        grabCooldown = 70;
        chargeCooldown = Math.min(chargeCooldown, 30);
        become(State.HUNTING);
    }

    /** The open direction with the most room to fly in. */
    private Vec3 widest() {
        Vec3 from = centre().add(0, 0.5, 0);
        Vec3 best = Vec3.directionFromRotation(0, getYRot());
        double most = -1;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double room = level().clip(new ClipContext(from, from.add(way.scale(14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().distanceTo(from)
                    + random.nextDouble() * 3;
            if (room <= most) continue;
            most = room;
            best = way;
        }
        return best;
    }

    /** Flying hurts nobody, the rock at the end of it does. */
    private void watchThrown() {
        LivingEntity flying = thrown;
        if (flying == null || !flying.isAlive() || flying.isRemoved() || ++thrownFor > 60) {
            thrown = null;
            return;
        }
        double moved = flying.position().subtract(thrownFrom).horizontalDistance();
        thrownFrom = flying.position();
        boolean stopped = thrownFor > 3 && moved < Math.max(0.12, thrownSpeed * 0.45);
        thrownSpeed = thrownFor > 3 ? moved : thrownSpeed;
        if (!stopped) return;
        thrown = null;
        flying.level().playSound(null, flying.blockPosition(), SoundEvents.PLAYER_BIG_FALL, getSoundSource(), 1.4F, 0.7F);
        flying.level().playSound(null, flying.blockPosition(), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 1.5F, 0.6F);
        for (int i = 0; i < 2; i++) if (!Anatomy.maul(flying)) plainDamage(flying, 4);
    }

    /** Blow after blow at whoever lies under it. Nobody can tell what the next one hits. */
    private void maul(LivingEntity caught) {
        navigation.stop();
        setDeltaMovement(0, 0, 0);
        if (!works(MAUL_TICKS)) return;
        level().broadcastEntityEvent(this, MAULED);
        playSound(random.nextBoolean() ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.6F);
        playSound(random.nextInt(3) == 0 ? SoundEvents.RAVAGER_ATTACK : SoundEvents.SPIDER_HURT, 1.3F, 0.6F + random.nextFloat() * 0.15F);
        if (!Anatomy.maul(caught)) plainDamage(caught, 5);
        if (!caught.isAlive() || stage() < MAULS) return;
        // Had enough, or picks up what is left
        if (random.nextBoolean()) {
            letGo(0, false);
        } else {
            heldFor = Math.max(heldFor, DRAGS_FIRST);
            choose(caught);
        }
    }

    private void takeLimb(int limbs) {
        int limb = random.nextInt(4);
        while ((limbs >> limb & 1) == 0) limb = (limb + 1) % 4;
        plan(Attack.TEAR);
        entityData.set(LIMB, (byte) limb);
    }

    private void yank(LivingEntity caught) {
        level().broadcastEntityEvent(this, YANKED);
        int stage = stage();
        Boolean over = Anatomy.tear(caught, limb(), stage);
        if (over == null) {
            plainDamage(caught, stage == 3 ? 9 : 4 + stage);
            over = stage >= 3;
        }
        playSound(stage >= 3 ? SoundEvents.SPIDER_DEATH : SoundEvents.SPIDER_HURT, 1.2F, 0.5F + random.nextFloat() * 0.15F);
        if (!over) return;
        lostLimbs++;
        choose(caught);
    }

    private void chew(LivingEntity caught) {
        level().broadcastEntityEvent(this, BITTEN);
        // Once its patience has run out, the next bite is the last.
        int stage = heldFor > PATIENCE ? BITES : stage();
        Boolean known = Anatomy.bite(caught, stage);
        playSound(SoundEvents.GENERIC_EAT, 1.4F, 0.55F + random.nextFloat() * 0.15F);
        playSound(SoundEvents.SPIDER_AMBIENT, 1.2F, 0.5F);
        if (known == null) plainDamage(caught, 4 + stage);
        else if (stage < BITES) return;
        if (stage < BITES || !caught.isAlive()) return;
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(HEAD_BITTEN_OFF), this);
        caught.getCombatTracker().recordDamage(source, caught.getHealth());
        caught.setHealth(0);
        caught.die(source);
    }

    private boolean findWall() {
        Vec3 from = centre();
        double nearest = 25;
        wall = null;
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            var hit = level().clip(new ClipContext(from, from.add(Math.cos(angle) * 5, 0.4, Math.sin(angle) * 5), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            double distance = hit.getLocation().distanceToSqr(from);
            if (hit.getType() != HitResult.Type.BLOCK || distance >= nearest) continue;
            nearest = distance;
            wall = hit.getLocation();
        }
        if (wall != null) return true;
        // Out in the open the ground has to do.
        var ground = level().clip(new ClipContext(from, from.add(0, -3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (ground.getType() == HitResult.Type.BLOCK) wall = ground.getLocation();
        return wall != null;
    }

    /** Draws back, then throws itself against the wall with its prey in front. */
    private void smash(LivingEntity caught) {
        navigation.stop();
        if (wall == null && !findWall()) {
            takeLimb(Math.max(1, Anatomy.limbs(caught)));
            return;
        }
        Vec3 way = wall.subtract(centre()).multiply(1, 0, 1);
        if (way.lengthSqr() > 0.3) face(wall);
        double distance = way.length();
        boolean windingUp = work() < 0.62F;
        if (distance > 0.1) setDeltaMovement(way.scale((windingUp ? distance < 3.6 ? -0.16 : 0.05 : distance > 1.5 ? 0.62 : 0.1) / distance).add(0, windingUp ? 0.03 : 0, 0));
        // Not slowed down by struggling; this is over in a moment.
        float work = work() + 1.0F / SMASH_TICKS;
        if (work < 1) {
            entityData.set(WORK, work);
            return;
        }
        entityData.set(WORK, 0.0F);
        int count = stage() + 1;
        entityData.set(STAGE, (byte) count);
        level().broadcastEntityEvent(this, SLAMMED);
        playSound(SoundEvents.ANVIL_LAND, 0.35F, 0.5F);
        playSound(SoundEvents.DEEPSLATE_BREAK, 2, 0.6F);
        BlockState rock = level().getBlockState(BlockPos.containing(wall.add(way.normalize().scale(0.1)).add(0, way.lengthSqr() < 0.3 ? -0.1 : 0, 0)));
        if (!rock.isAir()) ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock), wall.x, wall.y + 0.3, wall.z, 30, 0.3, 0.4, 0.3, 0.1);
        Boolean out = Anatomy.slam(caught, count);
        if (out == null) plainDamage(caught, 5);
        if (count >= 6) choose(caught);
    }

    private void plainDamage(LivingEntity caught, float amount) {
        caught.invulnerableTime = 0;
        caught.hurt(damageSources().mobAttack(this), amount);
    }

    /** One press of the jump key by someone who is held. */
    public void struggle(LivingEntity caught) {
        if (!isHolding() || getFirstPassenger() != caught || Anatomy.isOut(caught)) return;
        // Every limb it already has makes this harder.
        float struggle = entityData.get(STRUGGLE) + Math.max(0.55F, 1 - 0.15F * lostLimbs);
        entityData.set(STRUGGLE, struggle);
        if (random.nextInt(3) == 0) playSound(SoundEvents.BONE_BLOCK_STEP, 0.7F, 1.2F);
        if (struggle >= STRUGGLES) letGo(0.45F, true);
    }

    private void letGo(float throwing, boolean forced) {
        Entity caught = getFirstPassenger();
        become(State.FLEEING);
        grabCooldown = GRAB_AGAIN;
        ejectPassengers();
        if (caught != null && throwing > 0) {
            Vec3 way = Vec3.directionFromRotation(-20, getYRot()).scale(throwing);
            caught.setDeltaMovement(way);
            caught.hurtMarked = true;
        }
        if (forced) {
            playSound(SoundEvents.SPIDER_DEATH, 1.6F, 0.6F);
            playSound(SoundEvents.RAVAGER_HURT, 1.2F, 1.3F);
            reel(30, Vec3.directionFromRotation(0, getYRot()).scale(-0.5));
        }
    }

    /** Knocked off its feet for a moment. */
    private void reel(int ticks, Vec3 push) {
        navigation.stop();
        staggered = ticks;
        steady = ticks + STEADY_FOR;
        setDeltaMovement(getDeltaMovement().add(push).add(0, 0.12, 0));
        hasImpulse = true;
        become(State.STAGGERED);
    }

    private void stagger() {
        setDeltaMovement(getDeltaMovement().multiply(0.9, 1, 0.9).add((random.nextDouble() - 0.5) * 0.05, onGround() ? 0 : -0.05, (random.nextDouble() - 0.5) * 0.05));
        if (inState % 6 == 0) playSound(SoundEvents.SPIDER_STEP, 0.8F, 0.6F);
        if (--staggered > 0) return;
        become(grabCooldown > 60 ? State.FLEEING : isPrey(getTarget()) ? State.HUNTING : State.LISTENING);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == YANKED || event == BITTEN || event == SLAMMED || event == MAULED) {
            jolt = 1;
            com.deeperslate.client.Held.jolt(this, event);
        } else {
            super.handleEntityEvent(event);
        }
    }

    private void flee() {
        if (inState % 10 == 1) crawlTo(farthest(), 1.3);
        if (inState > 70) become(isPrey(getTarget()) ? State.HUNTING : State.LISTENING);
    }

    private void crawlTo(Vec3 to, double speed) {
        navigation.moveTo(to.x, to.y, to.z, speed);
    }

    private Vec3 somewhere(int reach) {
        for (int i = 0; i < 12; i++) {
            BlockPos pos = blockPosition().offset(random.nextInt(reach * 2 + 1) - reach, random.nextInt(7) - 3, random.nextInt(reach * 2 + 1) - reach);
            if (level().isLoaded(pos) && level().isEmptyBlock(pos)) return pos.getCenter();
        }
        return position();
    }

    /** The open spot farthest from any player that isn't in its grip. */
    private Vec3 farthest() {
        Vec3 best = position();
        double most = -1;
        for (int i = 0; i < 10; i++) {
            Vec3 spot = somewhere(16);
            double distance = spot.distanceToSqr(position());
            for (Player player : level().players()) {
                if (player.getVehicle() != this && !player.isSpectator()) distance = Math.min(distance, spot.distanceToSqr(player.position()));
            }
            if (distance > most) {
                most = distance;
                best = spot;
            }
        }
        return best;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() == this) return false;
        boolean hurt = super.hurt(source, amount);
        if (!hurt || level().isClientSide) return hurt;
        if (isDeadOrDying()) return true;
        if (isHolding()) {
            hurtWhileHolding += amount * (source.is(DamageTypeTags.IS_PROJECTILE) ? SHOT_COUNTS : 1);
            if (hurtWhileHolding >= LETS_GO) letGo(0.3F, true);
            return true;
        }
        if (source.getEntity() instanceof LivingEntity attacker) alert(attacker);
        if (amount >= STAGGERS && steady == 0 && !isHolding()) {
            Vec3 from = source.getSourcePosition();
            Vec3 push = from == null ? Vec3.ZERO : position().subtract(from).multiply(1, 0, 1).normalize().scale(Math.min(0.6, 0.12 + amount * 0.025));
            reel((int) Math.min(34, 12 + amount), push);
        }
        return hurt;
    }

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        if (!hasPassenger(rider)) return;
        Vec3 spot = roomFor(rider);
        move.accept(rider, spot.x, spot.y, spot.z);
        // Face to face
        if (rider instanceof LivingEntity living && attack() != Attack.CARRY) living.yBodyRot = yBodyRot + 180;
    }

    /** In front of its face, or closer where the rock leaves no room for that. Nobody is ever pushed into a wall. */
    private Vec3 roomFor(Entity rider) {
        if (isMauling()) {
            // Their head lies a little ahead of its chest; the body is drawn underneath.
            Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
            for (double reach = 0.85; reach > -0.1; reach -= 0.17) {
                for (double height = 0.02; height > -1.4; height -= 0.1) {
                    Vec3 lower = position().add(ahead.x * reach, height - 0.1, ahead.z * reach);
                    if (level().noCollision(rider, rider.getDimensions(Pose.SWIMMING).makeBoundingBox(lower).deflate(0.01))) continue;
                    Vec3 spot = lower.add(0, 0.1, 0);
                    if (level().noCollision(rider, rider.getDimensions(Pose.SWIMMING).makeBoundingBox(spot).deflate(0.01))) return spot;
                    break;
                }
            }
            return position();
        }
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        float tall = rider.getBbHeight();
        double[] heights = {0.35 - tall * 0.35 + lift(), 0.35 - tall * 0.35, 0.02, getBbHeight() - tall - 0.02};
        for (double reach = attack() == Attack.CARRY ? 1.1 : 1.72; reach > -0.1; reach -= 0.27) {
            for (double height : heights) {
                Vec3 spot = position().add(ahead.x * reach, height, ahead.z * reach);
                if (level().noCollision(rider, rider.getDimensions(rider.getPose()).makeBoundingBox(spot).deflate(0.01))) return spot;
            }
        }
        return position();
    }

    /** Lifted before a blow, and dangling a little all the time. */
    private double lift() {
        if (attack() == Attack.THROW) return 0.12 + 0.75 * Math.min(1, work() * 1.6);
        if (attack() != Attack.SMASH) return 0.12;
        float work = work();
        return 0.12 + 0.6 * (work < 0.62F ? Math.sin(work / 0.62 * Math.PI / 2) : Math.max(0, 1 - (work - 0.62) / 0.2));
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        return roomFor(rider);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** So that whoever is held can hit it. */
    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeRiddenUnderFluidType(net.minecraftforge.fluids.FluidType type, Entity rider) {
        return true;
    }

    /** The arms are pinned, so a shot in its grip either goes wild or hits at point blank. Without this it would pass through. */
    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof LivingEntity shooter) || !(shooter.getVehicle() instanceof Reacher reacher) || !reacher.isHolding()) return;
        Vec3 to = reacher.centre().subtract(shooter.getEyePosition()).normalize();
        if (shooter.getLookAngle().dot(to) < 0.45 || reacher.random.nextFloat() < WILD_SHOT) return;
        float damage = shot instanceof AbstractArrow arrow ? (float) Math.min(45, arrow.getBaseDamage() * Math.max(1, arrow.getDeltaMovement().length())) : 9;
        event.setCanceled(true);
        reacher.invulnerableTime = 0;
        reacher.hurt(reacher.damageSources().mobProjectile(shot, shooter), damage);
    }

    /** Dead things hold nobody. */
    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) {
            become(State.LISTENING);
            ejectPassengers();
        }
        super.die(source);
    }

    /** It doesn't vanish: the body stays where it fell for a while. */
    @Override
    protected void tickDeath() {
        if (!level().isClientSide && isVehicle()) ejectPassengers();
        if (++deathTime < LIES_FOR || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !isDeadOrDying();
    }

    @Override
    public boolean isPushable() {
        return super.isPushable() && !isDeadOrDying();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home == null) return;
        tag.putDouble("HomeX", home.x);
        tag.putDouble("HomeY", home.y);
        tag.putDouble("HomeZ", home.z);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HomeX")) home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
    }

    /** Sneaking doesn't get anyone out of this. */
    @SubscribeEvent
    public static void onDismount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof Reacher reacher && reacher.isHolding()
                && reacher.isAlive() && !reacher.isRemoved() && event.getEntityMounting() instanceof Player player && player.isAlive() && player.isShiftKeyDown()) {
            event.setCanceled(true);
        }
    }

    public static boolean canSpawn(EntityType<Reacher> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random) && reason == MobSpawnType.NATURAL) return false;
        if (reason != MobSpawnType.NATURAL) return true;
        return pos.getY() < Depths.DEEPSLATE_TOP - 10 && !isNear(level.getLevel(), pos.getCenter(), CROWDED);
    }

    public static boolean isNear(ServerLevel level, Vec3 at, double within) {
        return !level.getEntitiesOfClass(Reacher.class, AABB.ofSize(at, within * 2, within * 2, within * 2)).isEmpty();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 90;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return random.nextInt(3) == 0 ? SoundEvents.RAVAGER_HURT : SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return isDeadOrDying() ? 0.5F : 0.55F + random.nextFloat() * 0.25F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // Every foot makes its own sound, see Legs.
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.5);
    }
}
