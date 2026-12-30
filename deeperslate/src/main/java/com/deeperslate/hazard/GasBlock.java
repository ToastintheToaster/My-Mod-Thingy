package com.deeperslate.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/** Heavy gas. It lies still until something next to it changes; then it sinks, drifts and slowly thins out. */
@SuppressWarnings("deprecation")
public class GasBlock extends Block {
    private static final DustParticleOptions HAZE = new DustParticleOptions(new Vector3f(0.62F, 0.68F, 0.25F), 1.3F);
    private static final float THINNING = 0.22F;

    public GasBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!(level instanceof ServerLevel server)) return;
        BlockState changed = level.getBlockState(from);
        if (Gas.isFlame(changed)) Gas.ignite(server, pos);
        else if (Gas.isFree(changed)) level.scheduleTick(pos, this, 6 + level.random.nextInt(14));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        for (Direction side : Direction.values()) {
            if (level.isLoaded(pos.relative(side)) && Gas.isFlame(level.getBlockState(pos.relative(side)))) {
                Gas.ignite(level, pos);
                return;
            }
        }
        BlockPos to = pos.below();
        if (!Gas.isFree(level.getBlockState(to))) to = pos.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
        if (!level.isLoaded(to) || !Gas.isFree(level.getBlockState(to))) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.isLoaded(pos.relative(side)) && Gas.isFree(level.getBlockState(pos.relative(side)))) {
                    level.scheduleTick(pos, this, 6 + random.nextInt(14));
                    return;
                }
            }
            return;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
        if (random.nextFloat() < THINNING) return;
        level.setBlock(to, state, UPDATE_ALL);
        level.scheduleTick(to, this, 8 + random.nextInt(14));
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server && Gas.setsAlight(entity)) Gas.ignite(server, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            level.addParticle(HAZE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
        // A faint hiss gives away gas behind a wall.
        if (random.nextInt(300) == 0) {
            level.playLocalSound(pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.12F, 0.5F + random.nextFloat() * 0.1F, false);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Only drawn where it borders open air. */
    @Override
    public boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        return neighbor.is(this) || neighbor.canOcclude();
    }
}
