package com.deeperslate.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Losing one of these, by any means, makes every connected one crumble. */
public class SuspiciousBlock extends Block {
    public SuspiciousBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!moved && !newState.is(this) && level instanceof ServerLevel server) Crumbling.spread(server, pos, this);
    }
}
