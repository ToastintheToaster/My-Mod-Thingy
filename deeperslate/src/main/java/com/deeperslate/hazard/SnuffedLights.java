package com.deeperslate.hazard;

import com.deeperslate.Deeperslate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** Torches and fires that the Hush put out, so that they burn again afterwards, even if the game was closed in between. */
public class SnuffedLights extends SavedData {
    private static final String NAME = "deeperslate_snuffed";
    private final Map<BlockPos, BlockState> lights = new HashMap<>();

    public static SnuffedLights of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> load(level, tag), SnuffedLights::new, NAME);
    }

    private static SnuffedLights load(ServerLevel level, CompoundTag tag) {
        SnuffedLights data = new SnuffedLights();
        for (Tag entry : tag.getList("Lights", Tag.TAG_COMPOUND)) {
            CompoundTag light = (CompoundTag) entry;
            data.lights.put(BlockPos.of(light.getLong("Pos")), NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), light.getCompound("State")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        lights.forEach((pos, state) -> {
            CompoundTag light = new CompoundTag();
            light.putLong("Pos", pos.asLong());
            light.put("State", NbtUtils.writeBlockState(state));
            list.add(light);
        });
        tag.put("Lights", list);
        return tag;
    }

    /** Lanterns are closed and keep burning. */
    public static boolean goesOut(BlockState state) {
        return state.getLightEmission() > 0 && out(state) != null;
    }

    @Nullable
    private static BlockState out(BlockState state) {
        if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)) return Deeperslate.SNUFFED_TORCH.get().defaultBlockState();
        if (state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) {
            return Deeperslate.SNUFFED_WALL_TORCH.get().defaultBlockState().setValue(WallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING));
        }
        if (state.getBlock() instanceof CampfireBlock || state.getBlock() instanceof AbstractCandleBlock) return state.setValue(BlockStateProperties.LIT, false);
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) return Blocks.AIR.defaultBlockState();
        return null;
    }

    public boolean snuff(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!goesOut(state)) return false;
        BlockState dark = out(state);
        // Fire stays out for good.
        if (!dark.isAir()) {
            lights.put(pos.immutable(), state);
            setDirty();
        }
        level.setBlock(pos, dark, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.7F + level.random.nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 5, 0.05, 0.1, 0.05, 0.01);
        return true;
    }

    /** What the light at this spot looked like before, if it is one of these. Lighting it by hand uses this too. */
    public boolean relight(ServerLevel level, BlockPos pos) {
        BlockState before = lights.remove(pos);
        if (before == null) return false;
        setDirty();
        BlockState now = level.getBlockState(pos);
        // Broken or replaced in the meantime.
        if (out(before) == null || !now.is(out(before).getBlock())) return false;
        level.setBlock(pos, before, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.25F, 1.6F);
        return true;
    }

    /** A few at a time, and only where the world is loaded. The others wait until someone comes back. */
    void restoreSome(ServerLevel level) {
        if (lights.isEmpty()) return;
        int left = 3;
        for (BlockPos pos : List.copyOf(lights.keySet())) {
            if (Hush.isSilent(level, pos) || !level.isLoaded(pos)) continue;
            relight(level, pos);
            if (--left == 0) return;
        }
    }
}
