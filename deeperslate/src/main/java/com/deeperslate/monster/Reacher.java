package com.deeperslate.monster;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.Hush;
import com.deeperslate.hazard.Noise;
import com.deeperslate.world.Depths;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * A blind thing on six long legs. It climbs along floors, walls and ceilings, follows noise, and snatches people to drag them
 * off into the dark. Sneaking fools it. Someone caught can struggle free, and a hard enough hit makes it let go.
 */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public class Reacher extends Monster {
    private enum State { LISTENING, HUNTING, REACHING, HOLDING, FLEEING }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Reacher.class, EntityDataSerializers.BYTE);

    private static final double GRABS_WITHIN = 4.4;
    private static final int WIND_UP = 14;
    private static final int LONGEST_HOLD = 220;
    private static final int SQUEEZE_EVERY = 25;
    private static final int STRUGGLES = 16;
    /** A single hit this hard, or as much in total while holding someone, makes it let go. */
    private static final float LETS_GO = 9;
    private static final int GRAB_AGAIN = 100;
    private static final double HOLD_ON = 2.9;
    private static final double CROWDED = 72;

    /** The client's legs, see there. */
    private Legs legs;
    private int inState;
    private int grabCooldown;
    private float struggle;
    private float hurtWhileHolding;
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
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, (byte) 0);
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
    public boolean onClimbable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        inState++;
        if (level().isClientSide) legs().tick(this);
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
        return entity instanceof LivingEntity living && living.isAlive() && canAttack(living)
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator())) && level().getDifficulty() != Difficulty.PEACEFUL;
    }

    private void listen() {
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        for (Player player : level().players()) {
            if (!isPrey(player)) continue;
            double distance = player.distanceTo(this);
            double heardFrom = noise(player) * (Hush.isSilent((ServerLevel) level(), blockPosition()) ? 1.5 : 1);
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
        playSound(Deeperslate.REACHER_SCREAM.get(), 1.6F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (grabCooldown > 0) grabCooldown--;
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
            playSound(Deeperslate.REACHER_SCREAM.get(), 1.0F, 1.35F);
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
            struggle = 0;
            hurtWhileHolding = 0;
            lair = farthest();
            become(State.HOLDING);
            if (target.startRiding(this, true)) {
                playSound(Deeperslate.REACHER_GRAB.get(), 1.4F, 0.9F + random.nextFloat() * 0.2F);
                target.hurt(damageSources().mobAttack(this), 3);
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

    private boolean isBlocking(LivingEntity target) {
        return target.isBlocking() && target.getLookAngle().dot(position().subtract(target.position()).normalize()) > 0.2;
    }

    private void drag() {
        Entity caught = getFirstPassenger();
        if (!(caught instanceof LivingEntity living) || !living.isAlive()) {
            letGo(0);
            return;
        }
        struggle = Math.max(0, struggle - 0.06F);
        if (lair != null && (inState % 10 == 0 || navigation.isDone())) crawlTo(lair, 0.62);
        if (lair != null && position().distanceToSqr(lair) < 6) lair = farthest();
        if (inState % SQUEEZE_EVERY == 0) {
            living.hurt(damageSources().mobAttack(this), 2);
            playSound(SoundEvents.BONE_BLOCK_HIT, 1, 0.6F);
        }
        if (inState > LONGEST_HOLD) letGo(0.9F);
    }

    /** One press of the jump key by someone who is held. */
    public void struggle(LivingEntity caught) {
        if (!isHolding() || getFirstPassenger() != caught) return;
        struggle++;
        playSound(SoundEvents.BONE_BLOCK_STEP, 0.7F, 1.2F);
        if (struggle >= STRUGGLES) letGo(0.35F);
    }

    /** 0 to 1, for the display of whoever is held. */
    public float struggled() {
        return Math.min(1, struggle / STRUGGLES);
    }

    private void letGo(float throwing) {
        Entity caught = getFirstPassenger();
        become(State.FLEEING);
        grabCooldown = GRAB_AGAIN;
        ejectPassengers();
        if (caught != null && throwing > 0) {
            Vec3 way = Vec3.directionFromRotation(-20, getYRot()).scale(throwing);
            caught.setDeltaMovement(way);
            caught.hurtMarked = true;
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
        if (isHolding()) {
            hurtWhileHolding += amount;
            if (hurtWhileHolding >= LETS_GO) {
                playSound(Deeperslate.REACHER_SCREAM.get(), 1.4F, 1.2F);
                letGo(0.3F);
            }
        } else if (amount >= LETS_GO * 1.5F && random.nextInt(3) == 0) {
            become(State.FLEEING);
        } else if (source.getEntity() instanceof LivingEntity attacker) {
            alert(attacker);
        }
        return hurt;
    }

    @Override
    protected void positionRider(Entity rider, MoveFunction move) {
        if (!hasPassenger(rider)) return;
        Vec3 spot = roomFor(rider);
        move.accept(rider, spot.x, spot.y, spot.z);
    }

    /** In front of its face, or closer where the rock leaves no room for that. Nobody is ever pushed into a wall. */
    private Vec3 roomFor(Entity rider) {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        float tall = rider.getBbHeight();
        double[] heights = {0.35 - tall * 0.35, 0.02, getBbHeight() - tall - 0.02};
        for (double reach = 1.35; reach > -0.1; reach -= 0.27) {
            for (double height : heights) {
                Vec3 spot = position().add(ahead.x * reach, height, ahead.z * reach);
                if (level().noCollision(rider, rider.getDimensions(rider.getPose()).makeBoundingBox(spot).deflate(0.01))) return spot;
            }
        }
        return position();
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
        return pos.getY() < Depths.COLD_TOP - 30 && !isNear(level.getLevel(), pos.getCenter(), CROWDED);
    }

    public static boolean isNear(ServerLevel level, Vec3 at, double within) {
        return !level.getEntitiesOfClass(Reacher.class, AABB.ofSize(at, within * 2, within * 2, within * 2)).isEmpty();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Deeperslate.REACHER_CLICK.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 110;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Deeperslate.REACHER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Deeperslate.REACHER_SCREAM.get();
    }

    @Override
    public float getVoicePitch() {
        return isDeadOrDying() ? 0.6F : super.getVoicePitch();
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
