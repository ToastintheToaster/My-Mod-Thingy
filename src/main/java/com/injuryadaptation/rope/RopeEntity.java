package com.injuryadaptation.rope;

import com.injuryadaptation.temperature.FrozenLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** A rope hooked to a block. It stands where the hook is; the rope itself hangs down from there. */
public class RopeEntity extends Entity {
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(RopeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WIND = SynchedEntityData.defineId(RopeEntity.class, EntityDataSerializers.FLOAT);
    private static final float UNROLLS = 0.9F;

    public final RopeBody body = new RopeBody();
    private float unrolled = 0.5F;
    private BlockPos hookedTo = BlockPos.ZERO;
    /** How many uses went into it. */
    private int pieces = 1;

    public RopeEntity(EntityType<? extends RopeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    void hang(BlockPos block, float length) {
        hookedTo = block.immutable();
        entityData.set(LENGTH, length);
    }

    void extend(float by) {
        entityData.set(LENGTH, length() + by);
        pieces++;
    }

    int pieces() {
        return pieces;
    }

    public float length() {
        return entityData.get(LENGTH);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(LENGTH, 1.0F);
        entityData.define(WIND, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            unrolled = Math.min(length(), unrolled + UNROLLS);
            body.tick(level(), position(), unrolled, entityData.get(WIND));
            return;
        }
        if (tickCount % 20 == 0) entityData.set(WIND, FrozenLayer.storm(this));
        if (tickCount % 10 == 0 && level().isLoaded(hookedTo)
                && level().getBlockState(hookedTo).getCollisionShape(level(), hookedTo).isEmpty()) {
            level().playSound(null, blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1, 0.8F);
            ((ServerLevel) level()).sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.STRING)),
                    getX(), getY() - 0.5, getZ(), 12, 0.1, 0.5, 0.1, 0.05);
            discard();
        }
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        Ropes.add(this);
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        Ropes.remove(this);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(position(), position()).inflate(length());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(LENGTH, Math.max(1, tag.getFloat("Length")));
        hookedTo = BlockPos.of(tag.getLong("Hook"));
        pieces = Math.max(1, tag.getInt("Pieces"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Length", length());
        tag.putLong("Hook", hookedTo.asLong());
        tag.putInt("Pieces", pieces);
    }
}
