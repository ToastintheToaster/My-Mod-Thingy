package com.deeperslate.trap;

import com.deeperslate.Deeperslate;
import com.deeperslate.monster.Reacher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class TriplineEntity extends BlockEntity {
    private static final int LONGEST = 7;
    /** Of the line above the floor: low enough to jump over. */
    public static final double HEIGHT = 0.28;
    private static final float POWER = 2.3F;
    /** How far the line goes, in blocks. */
    private int length;
    private int age;
    private int fuse;

    public TriplineEntity(BlockPos pos, BlockState state) {
        super(Deeperslate.TRIPLINE_ENTITY.get(), pos, state);
    }

    public int length() {
        return length;
    }

    static void tick(Level level, BlockPos pos, BlockState state, TriplineEntity line) {
        Direction facing = state.getValue(TriplineBlock.FACING);
        if (line.age++ % 10 == 0) {
            line.length = 0;
            BlockPos.MutableBlockPos at = pos.mutable();
            while (line.length < LONGEST && level.isLoaded(at.move(facing)) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) line.length++;
        }
        if (level.isClientSide) return;
        if (state.getValue(TriplineBlock.LIT)) {
            if (++line.fuse % 3 == 0) ((ServerLevel) level).sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 2, 0.1, 0.05, 0.1, 0.02);
            if (line.fuse >= TriplineBlock.FUSE) {
                level.removeBlock(pos, false);
                explode(level, pos, state);
            }
            return;
        }
        if (line.length == 0) return;
        Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + HEIGHT, pos.getZ() + 0.5);
        AABB reach = new AABB(from, from.add(Vec3.atLowerCornerOf(facing.getNormal()).scale(line.length + 0.5))).inflate(0.02);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, reach)) {
            if (entity instanceof Player player && (player.isSpectator() || player.isCreative()) || entity instanceof Reacher) continue;
            level.setBlock(pos, state.setValue(TriplineBlock.LIT, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 1.2F, 1.4F);
            level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1.5F);
            return;
        }
    }

    static void explode(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(TriplineBlock.FACING);
        level.explode(null, pos.getX() + 0.5 + facing.getStepX() * 0.3, pos.getY() + 0.4, pos.getZ() + 0.5 + facing.getStepZ() * 0.3, POWER, Level.ExplosionInteraction.NONE);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(LONGEST);
    }
}
