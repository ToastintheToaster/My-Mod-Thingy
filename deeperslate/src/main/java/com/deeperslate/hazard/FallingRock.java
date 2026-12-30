package com.deeperslate.hazard;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkHooks;

/** A rock from a cave-in. It never becomes a block, and is gone when the cave-in is over. */
public class FallingRock extends Entity {
    private static final EntityDataAccessor<BlockState> LOOK = SynchedEntityData.defineId(FallingRock.class, EntityDataSerializers.BLOCK_STATE);
    private static final int LONGEST_LIFE = 20 * 60;

    private int life = 200;
    private double startY;
    private boolean landed;

    public FallingRock(EntityType<?> type, Level level) {
        super(type, level);
    }

    public FallingRock(ServerLevel level, BlockPos pos, BlockState look, int life) {
        this(Deeperslate.FALLING_ROCK.get(), level);
        setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        this.life = Math.min(life, LONGEST_LIFE);
        this.startY = getY();
        entityData.set(LOOK, look);
    }

    public BlockState look() {
        return entityData.get(LOOK);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(LOOK, Blocks.COBBLESTONE.defaultBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.045, 0));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.98));
        if (!(level() instanceof ServerLevel level)) return;
        if (!landed) crush();
        if (onGround() && !landed) {
            landed = true;
            level.playSound(null, blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.2F, 0.6F + random.nextFloat() * 0.2F);
            dust(level, 12);
        }
        if (tickCount > life) {
            dust(level, 25);
            discard();
        }
    }

    private void crush() {
        if (getDeltaMovement().y > -0.15) return;
        float damage = Mth.clamp(6 + (float) (startY - getY()) * 0.6F, 6, 16) * Config.CAVE_IN_DAMAGE.get().floatValue();
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.05), Entity::isAlive)) {
            victim.hurt(damageSources().fallingBlock(this), damage);
        }
    }

    private void dust(ServerLevel level, int amount) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, look()), getX(), getY() + 0.4, getZ(), amount, 0.35, 0.3, 0.35, 0.05);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
