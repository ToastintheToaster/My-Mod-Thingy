package com.deeperslate.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Stalactites and stalagmites. A stalactite that loses its hold falls and lands point first. */
@SuppressWarnings("deprecation")
public class SpikeBlock extends Block implements Fallable {
    /** Where the point is. */
    public static final DirectionProperty POINTS = BlockStateProperties.VERTICAL_DIRECTION;
    public static final EnumProperty<DripstoneThickness> THICKNESS =
            EnumProperty.create("thickness", DripstoneThickness.class, t -> t != DripstoneThickness.TIP_MERGE);

    private static final VoxelShape TIP = Block.box(5, 0, 5, 11, 12, 11);
    private static final VoxelShape HANGING_TIP = Block.box(5, 4, 5, 11, 16, 11);
    private static final VoxelShape FRUSTUM = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape MIDDLE = Block.box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape BASE = Block.box(2, 0, 2, 14, 16, 14);

    private static final float DAMAGE_PER_BLOCK = 2.0F;
    private static final int MOST_DAMAGE = 20;
    private static final int LONGEST = 16;

    public SpikeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POINTS, Direction.UP).setValue(THICKNESS, DripstoneThickness.TIP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POINTS, THICKNESS);
    }

    public static boolean isHanging(BlockState state) {
        return state.getBlock() instanceof SpikeBlock && state.getValue(POINTS) == Direction.DOWN;
    }

    private boolean continues(BlockState state, Direction points) {
        return state.is(this) && state.getValue(POINTS) == points;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction points = state.getValue(POINTS);
        BlockPos held = pos.relative(points.getOpposite());
        BlockState holder = level.getBlockState(held);
        return continues(holder, points) || holder.isFaceSturdy(level, held, points, SupportType.CENTER);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction looking = context.getNearestLookingVerticalDirection();
        for (Direction points : new Direction[] {looking.getOpposite(), looking}) {
            BlockState state = defaultBlockState().setValue(POINTS, points);
            if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
                return state.setValue(THICKNESS, thickness(context.getLevel(), context.getClickedPos(), points));
            }
        }
        return null;
    }

    private DripstoneThickness thickness(LevelReader level, BlockPos pos, Direction points) {
        BlockState ahead = level.getBlockState(pos.relative(points));
        if (!continues(ahead, points)) return DripstoneThickness.TIP;
        if (ahead.getValue(THICKNESS) == DripstoneThickness.TIP) return DripstoneThickness.FRUSTUM;
        return continues(level.getBlockState(pos.relative(points.getOpposite())), points) ? DripstoneThickness.MIDDLE : DripstoneThickness.BASE;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side.getAxis() != Direction.Axis.Y) return state;
        if (side == state.getValue(POINTS).getOpposite() && !state.canSurvive(level, pos)) {
            level.scheduleTick(pos, this, state.getValue(POINTS) == Direction.DOWN ? 2 : 1);
            return state;
        }
        return state.setValue(THICKNESS, thickness(level, pos, state.getValue(POINTS)));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.canSurvive(level, pos)) return;
        if (state.getValue(POINTS) == Direction.DOWN) drop(level, pos);
        else level.destroyBlock(pos, true);
    }

    /** Lets everything hanging from here down fall. */
    public static void drop(ServerLevel level, BlockPos top) {
        BlockPos.MutableBlockPos pos = top.mutable();
        for (int length = 1; length <= LONGEST && isHanging(level.getBlockState(pos)); length++) {
            BlockState state = level.getBlockState(pos);
            FallingBlockEntity entity = FallingBlockEntity.fall(level, pos.immutable(), state);
            entity.disableDrop();
            // Only the point does damage, the more the longer the spike.
            if (state.getValue(THICKNESS) == DripstoneThickness.TIP) entity.setHurtsEntities(DAMAGE_PER_BLOCK + length * 0.5F, MOST_DAMAGE);
            pos.move(Direction.DOWN);
        }
    }

    @Override
    public void onBrokenAfterFall(Level level, BlockPos pos, FallingBlockEntity entity) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(entity.getBlockState()));
        level.playSound(null, pos, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.BLOCKS, 1.5F, 0.7F);
    }

    @Override
    public DamageSource getFallDamageSource(Entity entity) {
        return entity.damageSources().fallingStalactite(entity);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        if (state.getValue(POINTS) == Direction.UP && state.getValue(THICKNESS) == DripstoneThickness.TIP) {
            entity.causeFallDamage(distance + 2, 2, level.damageSources().stalagmite());
        } else {
            super.fallOn(level, state, pos, entity, distance);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(THICKNESS)) {
            case TIP -> state.getValue(POINTS) == Direction.DOWN ? HANGING_TIP : TIP;
            case FRUSTUM -> FRUSTUM;
            case MIDDLE -> MIDDLE;
            default -> BASE;
        };
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }
}
