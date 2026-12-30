package com.deeperslate.hazard;

import com.deeperslate.Deeperslate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import org.jetbrains.annotations.Nullable;

/** A sheet of ice over a pit. The first step breaks it, and the break runs through the whole sheet. */
public class ThinIceBlock extends HalfTransparentBlock {
    private static final TagKey<Item> SOFT_BOOTS = TagKey.create(Registries.ITEM, new ResourceLocation(Deeperslate.ID, "soft_boots"));
    public static final int BREAKS_AFTER = 3;
    public static final int BREAKS_AFTER_SOFT = 30;

    public ThinIceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity walker) || level.getBlockTicks().hasScheduledTick(pos, this)) return;
        boolean soft = walker.getItemBySlot(EquipmentSlot.FEET).is(SOFT_BOOTS);
        level.scheduleTick(pos, this, soft ? BREAKS_AFTER_SOFT : BREAKS_AFTER);
        level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 1.0F, soft ? 0.6F : 0.8F);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        if (!level.isClientSide && distance > 0.8F) level.scheduleTick(pos, this, 1);
        super.fallOn(level, state, pos, entity, distance);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.destroyBlock(pos, false);
        for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (level.isLoaded(next) && level.getBlockState(next).is(this)) level.scheduleTick(next.immutable(), this, 1);
        }
    }

    /** Animals and monsters know better. */
    @Nullable
    @Override
    public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return BlockPathTypes.DAMAGE_OTHER;
    }
}
