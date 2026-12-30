package com.deeperslate.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.GravelBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Gravel heavy enough to hurt whoever it lands on. */
public class HeavyGravelBlock extends GravelBlock {
    public static final float DAMAGE_PER_BLOCK = 2.0F;
    public static final int MOST_DAMAGE = 14;

    public HeavyGravelBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void falling(FallingBlockEntity entity) {
        entity.setHurtsEntities(DAMAGE_PER_BLOCK, MOST_DAMAGE);
    }

    @Override
    public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) {
        return 0xFF37373B;
    }
}
