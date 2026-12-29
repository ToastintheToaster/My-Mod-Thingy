package com.injuryadaptation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side store of partly mined blocks. Shared, so another player can finish the job. */
public final class MiningProgress {
    private static final float MIN_SAVED = 0.02F;
    /** Kept below 1 so finishing a block always takes at least one more hit. */
    private static final float MAX_SAVED = 0.95F;

    private record Entry(Block block, float progress, long savedAt) {}

    private static final Map<ServerLevel, Map<BlockPos, Entry>> LEVELS = new WeakHashMap<>();

    public static void save(ServerLevel level, BlockPos pos, float progress) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || progress < MIN_SAVED) return;
        BlockPos key = pos.immutable();
        float kept = Math.min(progress, MAX_SAVED);
        LEVELS.computeIfAbsent(level, l -> new HashMap<>())
                .put(key, new Entry(state.getBlock(), kept, level.getGameTime()));
        Network.sendProgress(level, key, kept);
    }

    public static float get(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Entry> map = LEVELS.get(level);
        Entry entry = map == null ? null : map.get(pos);
        return entry != null && level.getBlockState(pos).is(entry.block) ? entry.progress : 0.0F;
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Entry> map = LEVELS.get(level);
        if (map != null && map.remove(pos) != null) Network.sendProgress(level, pos.immutable(), 0.0F);
    }

    /** Drops entries whose block changed (explosions, pistons, commands) or that expired. */
    public static void cleanUp(ServerLevel level) {
        Map<BlockPos, Entry> map = LEVELS.get(level);
        if (map == null) return;
        long maxAge = Config.PROGRESS_EXPIRY_MINUTES.get() * 1200L;
        Iterator<Map.Entry<BlockPos, Entry>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Entry> e = it.next();
            BlockPos pos = e.getKey();
            boolean expired = maxAge > 0 && level.getGameTime() - e.getValue().savedAt > maxAge;
            boolean changed = level.isLoaded(pos) && !level.getBlockState(pos).is(e.getValue().block);
            if (expired || changed) {
                it.remove();
                Network.sendProgress(level, pos, 0.0F);
            }
        }
    }

    public static void sendChunk(ServerLevel level, ChunkPos chunk, ServerPlayer player) {
        Map<BlockPos, Entry> map = LEVELS.get(level);
        if (map == null) return;
        map.forEach((pos, entry) -> {
            if (pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z) {
                Network.sendProgressTo(player, pos, entry.progress);
            }
        });
    }

    private MiningProgress() {}
}
