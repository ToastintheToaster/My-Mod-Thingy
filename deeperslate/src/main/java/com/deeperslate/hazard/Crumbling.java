package com.deeperslate.hazard;

import com.deeperslate.Deeperslate;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent.Unload;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Veins of suspicious deeperslate that are cracking, all together. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Crumbling {
    private static final int MOST_BLOCKS = 600;
    private static final int TICKS_PER_CRACK = 3;
    private static final int CRACKS = 10;
    private static final float DROP_CHANCE = 0.3F;
    private static final int MOST_PARTICLES = 60;

    private static final class Vein {
        final Block block;
        final List<BlockPos> blocks = new ArrayList<>();
        /** Only cracks that someone could see are sent to players. */
        final List<BlockPos> visible = new ArrayList<>();
        int age;

        Vein(Block block) {
            this.block = block;
        }
    }

    private static final class Site {
        final List<Vein> veins = new ArrayList<>();
        final LongSet cracking = new LongOpenHashSet();
    }

    private static final Map<ServerLevel, Site> SITES = new WeakHashMap<>();

    private Crumbling() {}

    static void spread(ServerLevel level, BlockPos broken, Block block) {
        Site site = SITES.computeIfAbsent(level, l -> new Site());
        Vein vein = new Vein(block);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(broken);
        while (!open.isEmpty() && vein.blocks.size() < MOST_BLOCKS) {
            BlockPos from = open.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = from.relative(side);
                if (site.cracking.contains(next.asLong()) || !level.isLoaded(next) || !level.getBlockState(next).is(block)) continue;
                site.cracking.add(next.asLong());
                vein.blocks.add(next);
                open.add(next);
            }
        }
        if (vein.blocks.isEmpty()) return;
        for (BlockPos pos : vein.blocks) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (level.isLoaded(next) && !level.getBlockState(next).isSolidRender(level, next)) {
                    vein.visible.add(pos);
                    break;
                }
            }
        }
        site.veins.add(vein);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        Site site = SITES.get(level);
        if (site == null) return;
        List<Vein> done = new ArrayList<>();
        for (Iterator<Vein> it = site.veins.iterator(); it.hasNext();) {
            Vein vein = it.next();
            if (vein.age % TICKS_PER_CRACK == 0) crack(level, vein, vein.age / TICKS_PER_CRACK);
            if (++vein.age > CRACKS * TICKS_PER_CRACK) {
                it.remove();
                done.add(vein);
            }
        }
        for (Vein vein : done) {
            fall(level, vein);
            for (BlockPos pos : vein.blocks) site.cracking.remove(pos.asLong());
        }
        if (site.veins.isEmpty()) SITES.remove(level);
    }

    private static void crack(ServerLevel level, Vein vein, int stage) {
        int shown = stage < CRACKS ? stage : -1;
        for (BlockPos pos : vein.visible) level.destroyBlockProgress(crackId(pos), pos, shown);
        if (stage % 2 == 0 && !vein.visible.isEmpty()) {
            BlockPos at = vein.visible.get(level.random.nextInt(vein.visible.size()));
            level.playSound(null, at, SoundEvents.DEEPSLATE_HIT, SoundSource.BLOCKS, 1.2F, 0.5F + stage * 0.04F);
        }
    }

    /** Players use small positive numbers for their own cracks. */
    private static int crackId(BlockPos pos) {
        return pos.hashCode() | 0x80000000;
    }

    private static void fall(ServerLevel level, Vein vein) {
        int particles = 0;
        for (BlockPos pos : vein.blocks) {
            BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
            if (!state.is(vein.block)) continue;
            if (level.random.nextFloat() < DROP_CHANCE) Block.dropResources(state, level, pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (particles < MOST_PARTICLES && level.random.nextInt(vein.blocks.size()) < MOST_PARTICLES) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                particles++;
            }
        }
        level.playSound(null, vein.blocks.get(0), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 3.0F, 0.5F);
    }

    @SubscribeEvent
    public static void onUnload(Unload event) {
        if (event.getLevel() instanceof ServerLevel level) SITES.remove(level);
    }
}
