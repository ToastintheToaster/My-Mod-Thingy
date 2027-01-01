package com.deeperslate.trap;

import com.deeperslate.Deeperslate;
import com.deeperslate.monster.Reacher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Iron jaws on the ground. They snap shut on a leg and hold it until they are pried open. Snow on top hides most of it. */
public class JawTrapBlock extends Block {
    public enum Jaws implements StringRepresentable {
        OPEN, BITING, SHUT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Deeperslate.ID, "jaw_trap"));
    public static final EnumProperty<Jaws> JAWS = EnumProperty.create("jaws", Jaws.class);
    public static final BooleanProperty SNOWY = BlockStateProperties.SNOWY;
    private static final int PRY = 7;
    public static final IntegerProperty PRIED = IntegerProperty.create("pried", 0, PRY);
    private static final VoxelShape FLAT = Block.box(1, 0, 1, 15, 3, 15);
    private static final VoxelShape UPRIGHT = Block.box(3, 0, 1, 13, 9, 15);
    private static final Vec3 STUCK = new Vec3(0.02, 0.05, 0.02);

    public JawTrapBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(JAWS, Jaws.OPEN).setValue(SNOWY, false).setValue(PRIED, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JAWS, SNOWY, PRIED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(SNOWY, context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.SNOW));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(JAWS) == Jaws.OPEN ? FLAT : UPRIGHT;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    private static boolean canCatch(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof Reacher) && !entity.isSpectator()
                && !(entity instanceof Player player && player.getAbilities().flying);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!canCatch(entity) || entity.getY() > pos.getY() + 0.3) return;
        if (state.getValue(JAWS) == Jaws.BITING) {
            entity.makeStuckInBlock(state, STUCK);
            return;
        }
        // Only on the plate in the middle.
        if (state.getValue(JAWS) != Jaws.OPEN || !(level instanceof ServerLevel server) || entity.distanceToSqr(pos.getX() + 0.5, entity.getY(), pos.getZ() + 0.5) > 0.36) return;
        level.setBlock(pos, state.setValue(JAWS, Jaws.BITING).setValue(PRIED, 0), UPDATE_ALL);
        level.playSound(null, pos, Deeperslate.JAWS_SNAP.get(), SoundSource.BLOCKS, 1.3F, 0.9F + level.random.nextFloat() * 0.2F);
        entity.setPos(pos.getX() + 0.5, entity.getY(), pos.getZ() + 0.5);
        entity.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE)), 6);
        if (entity instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("message.deeperslate.jaw_trap"), true);
        server.scheduleTick(pos, this, 20);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(JAWS) != Jaws.BITING) return;
        List<LivingEntity> held = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), JawTrapBlock::canCatch);
        // Animals and monsters tear themselves loose after a while.
        if (held.isEmpty() || held.stream().noneMatch(Player.class::isInstance) && random.nextInt(12) == 0) {
            level.setBlock(pos, state.setValue(JAWS, Jaws.SHUT).setValue(PRIED, 0), UPDATE_ALL);
            return;
        }
        level.scheduleTick(pos, this, 20);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Jaws jaws = state.getValue(JAWS);
        if (jaws == Jaws.OPEN) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (state.getValue(PRIED) < PRY) {
            level.setBlock(pos, state.setValue(PRIED, state.getValue(PRIED) + 1), UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1, 0.6F + state.getValue(PRIED) * 0.07F);
            return InteractionResult.CONSUME;
        }
        // Pried off a leg it stays shut, otherwise it is set again.
        level.setBlock(pos, state.setValue(JAWS, jaws == Jaws.BITING ? Jaws.SHUT : Jaws.OPEN).setValue(PRIED, 0), UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 0.7F);
        return InteractionResult.CONSUME;
    }
}
