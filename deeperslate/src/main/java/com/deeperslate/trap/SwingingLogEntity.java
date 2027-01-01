package com.deeperslate.trap;

import com.deeperslate.Deeperslate;
import com.deeperslate.monster.Reacher;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The log is a real pendulum: how long the chains are decides how long it takes, and it loses swing until it is winched up again. */
public class SwingingLogEntity extends BlockEntity {
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Deeperslate.ID, "swinging_log"));
    private static final int SHORTEST = 2;
    private static final int LONGEST = 7;
    private static final double RAISED = Math.toRadians(82);
    private static final double GRAVITY = 0.055;
    private static final double LOSES = 0.011;
    private static final int SWINGS = 190;
    private static final int WINCH = 80;
    /** Half of its size across the passage, and half its thickness. */
    public static final double HALF_LENGTH = 1.45;
    public static final double THICK = 0.42;

    private double length = 3;
    private int age;
    /** Ticks since it was let go, or -1. */
    private int swinging = -1;
    private final Map<Entity, Integer> hit = new WeakHashMap<>();

    public SwingingLogEntity(BlockPos pos, BlockState state) {
        super(Deeperslate.SWINGING_LOG_ENTITY.get(), pos, state);
    }

    public double length() {
        return length;
    }

    public boolean isSwinging() {
        return swinging >= 0;
    }

    /** From hanging straight down, in radians. */
    public double angle(float partialTick) {
        if (swinging < 0) return RAISED;
        double time = swinging + partialTick;
        double speed = Math.sqrt(GRAVITY / length);
        if (time < SWINGS) return swing(time, speed);
        return Mth.lerp(Mth.clamp((time - SWINGS) / WINCH, 0, 1), swing(SWINGS, speed), RAISED);
    }

    private static double swing(double time, double speed) {
        return RAISED * Math.cos(time * speed) * Math.exp(-time * LOSES);
    }

    /** The middle of the log. */
    public Vec3 log(float partialTick) {
        double angle = angle(partialTick);
        Direction facing = getBlockState().getValue(SwingingLogBlock.FACING);
        double out = Math.sin(angle) * length;
        return new Vec3(worldPosition.getX() + 0.5 + facing.getStepX() * out, worldPosition.getY() + 0.6 - Math.cos(angle) * length, worldPosition.getZ() + 0.5 + facing.getStepZ() * out);
    }

    static void tick(Level level, BlockPos pos, BlockState state, SwingingLogEntity trap) {
        if (trap.age++ % 20 == 0 && trap.swinging < 0) trap.measure(level);
        if (trap.swinging >= 0 && ++trap.swinging > SWINGS + WINCH) trap.swinging = -1;
        if (!(level instanceof ServerLevel server)) return;
        if (trap.swinging < 0) {
            AABB below = new AABB(pos).inflate(0.55, 0, 0.55).expandTowards(0, -trap.length - 1.2, 0);
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, below, SwingingLogEntity::counts)) {
                trap.release(server);
                break;
            }
            return;
        }
        if (trap.swinging < SWINGS) trap.strike(server);
        else if (trap.swinging % 12 == 0) level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.5F, 0.6F);
    }

    private static boolean counts(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof Reacher) && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private void measure(Level level) {
        int free = 0;
        BlockPos.MutableBlockPos at = worldPosition.mutable();
        while (free < LONGEST + 1 && level.isLoaded(at.move(Direction.DOWN)) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) free++;
        // At chest height.
        length = Mth.clamp(free - 0.6, SHORTEST, LONGEST);
    }

    public void release(ServerLevel level) {
        if (swinging >= 0) return;
        level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
        level.playSound(null, worldPosition, Deeperslate.LOG_CREAK.get(), SoundSource.BLOCKS, 1.6F, 0.9F + level.random.nextFloat() * 0.2F);
        hit.clear();
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != 1) return super.triggerEvent(id, value);
        swinging = 0;
        return true;
    }

    private void strike(ServerLevel level) {
        Vec3 before = log(-1);
        Vec3 now = log(0);
        Vec3 moved = now.subtract(before);
        double speed = moved.length();
        if (speed < 0.06) return;
        boolean alongZ = getBlockState().getValue(SwingingLogBlock.FACING).getAxis() == Direction.Axis.Z;
        AABB box = new AABB(before, now).inflate(alongZ ? HALF_LENGTH : THICK, THICK, alongZ ? THICK : HALF_LENGTH);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, SwingingLogEntity::counts)) {
            Integer last = hit.get(entity);
            if (last != null && swinging - last < 14) continue;
            hit.put(entity, swinging);
            DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), worldPosition.getCenter());
            entity.hurt(source, (float) Math.min(13, 3 + speed * 20));
            entity.setDeltaMovement(moved.normalize().scale(0.35 + speed * 1.6).add(0, 0.32, 0));
            entity.hurtMarked = true;
            level.playSound(null, entity.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.8F, 0.6F);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(LONGEST + 2);
    }
}
