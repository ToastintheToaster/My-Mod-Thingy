package com.deeperslate.world;

import com.deeperslate.Deeperslate;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/**
 * Chunks saved when the world was less deep: by an older version of this mod, or before it was added.
 * What is missing below is filled with solid rock, so nobody falls out of the world at the border to new
 * chunks, and values counted from the bottom of the world are corrected. Works for any old and new depth.
 */
public final class OldChunks {
    private static final String BEDROCK = "minecraft:bedrock";

    private OldChunks() {}

    /** Changes the saved chunk before the game reads it. */
    public static void deepen(ServerLevel level, CompoundTag chunk) {
        if (!chunk.contains("yPos", Tag.TAG_INT)) return;
        int old = chunk.getInt("yPos");
        int now = level.getMinSection();
        if (old <= now) return;
        chunk.putInt("yPos", now);
        // Surface heights and carved spots are counted from the bottom; the game works them out again.
        chunk.remove("Heightmaps");
        chunk.remove("CarvingMasks");
        ListTag waiting = chunk.getList("PostProcessing", Tag.TAG_LIST);
        if (!waiting.isEmpty()) for (int i = old; i > now; i--) waiting.add(0, new ListTag());
        if (Depths.isDeepWorld(level)) fill(chunk, old, now);
    }

    private static void fill(CompoundTag chunk, int old, int now) {
        ListTag sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        CompoundTag lowest = null;
        for (int i = 0; i < sections.size(); i++) {
            if (sections.getCompound(i).getByte("Y") == old) lowest = sections.getCompound(i);
        }
        if (lowest == null || !lowest.contains("block_states")) return;
        ListTag palette = lowest.getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
        // Terrain not made yet will be made at the new depth.
        if (palette.size() == 1 && palette.getCompound(0).getString("Name").equals("minecraft:air")) return;
        for (int i = 0; i < palette.size(); i++) {
            if (palette.getCompound(i).getString("Name").equals(BEDROCK)) palette.set(i, rock(old));
        }
        sections.removeIf(section -> ((CompoundTag) section).getByte("Y") < old);
        for (int y = now; y < old; y++) {
            CompoundTag states = new CompoundTag();
            ListTag blocks = new ListTag();
            blocks.add(rock(y));
            if (y == now) {
                CompoundTag bedrock = new CompoundTag();
                bedrock.putString("Name", BEDROCK);
                blocks.add(bedrock);
                // Four bits for each block, the lowest layer first.
                long[] data = new long[256];
                Arrays.fill(data, 0, 16, 0x1111111111111111L);
                states.put("data", new LongArrayTag(data));
            }
            states.put("palette", blocks);
            CompoundTag section = new CompoundTag();
            section.putByte("Y", (byte) y);
            section.put("block_states", states);
            if (lowest.contains("biomes")) section.put("biomes", lowest.get("biomes").copy());
            sections.add(section);
        }
    }

    private static CompoundTag rock(int section) {
        CompoundTag state = new CompoundTag();
        state.putString("Name", section * 16 < Depths.COLD_TOP ? Deeperslate.ID + ":deeperslate" : "minecraft:deepslate");
        CompoundTag properties = new CompoundTag();
        properties.putString("axis", "y");
        state.put("Properties", properties);
        return state;
    }
}
