package com.injuryadaptation.client;

import com.injuryadaptation.WorkingHand;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;

/** Client copy of saved mining progress, plus the lingering crack overlay. */
public final class ClientState {
    private record Entry(int crackId, float progress) {}

    private static final Map<BlockPos, Entry> PROGRESS = new HashMap<>();
    /** Crack overlays are keyed by entity id; start far above any real one. */
    private static int nextCrackId = 1 << 30;

    public static void applyHand(int entityId, boolean switched) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == entityId) {
            WorkingHand.setLocal(mc.player, switched);
        } else if (mc.level != null && mc.level.getEntity(entityId) instanceof Player player) {
            WorkingHand.setLocal(player, switched);
        }
    }

    public static void applyHanging(int entityId, boolean hanging) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(entityId) instanceof Player player && player != mc.player) {
            ((WorkingHand.Holder) player).injuryAdaptation$setHanging(hanging);
        }
    }

    public static float getProgress(BlockPos pos) {
        Entry entry = PROGRESS.get(pos);
        return entry == null ? 0.0F : entry.progress;
    }

    public static void setProgress(BlockPos pos, float progress) {
        BlockPos key = pos.immutable();
        Entry old = PROGRESS.get(key);
        if (progress <= 0.0F) {
            PROGRESS.remove(key);
            if (old != null) draw(key, old.crackId, -1);
            return;
        }
        Entry entry = new Entry(old == null ? nextCrackId++ : old.crackId, Math.min(progress, 0.95F));
        PROGRESS.put(key, entry);
        draw(key, entry);
    }

    /** The renderer forgets cracks after 400 ticks without an update. */
    static void refreshCracks() {
        PROGRESS.forEach(ClientState::draw);
    }

    static void forgetChunk(ChunkPos chunk) {
        Iterator<Map.Entry<BlockPos, Entry>> it = PROGRESS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Entry> e = it.next();
            if (e.getKey().getX() >> 4 == chunk.x && e.getKey().getZ() >> 4 == chunk.z) {
                draw(e.getKey(), e.getValue().crackId, -1);
                it.remove();
            }
        }
    }

    static void clear() {
        PROGRESS.clear();
    }

    private static void draw(BlockPos pos, Entry entry) {
        draw(pos, entry.crackId, (int) (entry.progress * 10.0F) - 1);
    }

    private static void draw(BlockPos pos, int crackId, int stage) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.level.destroyBlockProgress(crackId, pos, stage);
    }

    private ClientState() {}
}
