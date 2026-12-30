package com.injuryadaptation.temperature;

import com.injuryadaptation.Config;
import com.injuryadaptation.InjuryAdaptation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Warmth in degrees from nearby hot blocks. It brings cold surroundings up to a comfortable
 * limit and no further, so sitting by a fire never causes heatstroke.
 */
public final class HeatSources {
    private static final int REACH = 5;
    private static final double FADE = 6.5;
    private static final double MOST = 22.0;
    /** What each source beyond the strongest one adds. */
    private static final double EXTRA_SHARE = 0.2;

    private static final TagKey<Block> EXTRA = tag(InjuryAdaptation.MOD_ID, "heat_sources");
    private static final TagKey<Block> BURNT_ON_FIRE = tag("burnt", "on_fire");
    private static final TagKey<Block> BURNT_ACTIVE_FIRE = tag("burnt", "active_fire");
    /** Modded heaters are recognised by name, but only while switched on. */
    private static final List<String> HEATER_NAMES = List.of("furnace", "oven", "stove", "kiln", "smelter", "smoker",
            "boiler", "brazier", "heater", "fireplace", "hearth", "campfire", "firepit", "fire_pit");

    private static TagKey<Block> tag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, new ResourceLocation(namespace, path));
    }

    /** Prototype: Pain's surrounding temperature with nearby heat added. */
    public static float warm(Player player, float ambient) {
        float limit = Config.HEAT_LIMIT.get().floatValue();
        if (ambient >= limit) return ambient;
        return Math.min(limit, ambient + (float) warmth(player));
    }

    public static double warmth(Player player) {
        BlockPos centre = player.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double strongest = 0.0;
        double total = 0.0;
        for (int x = -REACH; x <= REACH; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -REACH; z <= REACH; z++) {
                    pos.setWithOffset(centre, x, y, z);
                    BlockState state = player.level().getBlockState(pos);
                    if (state.isAir()) continue;
                    double heat = heatOf(state);
                    if (heat <= 0.0) continue;
                    heat *= Math.max(0.0, 1.0 - Math.sqrt(x * x + y * y + z * z) / FADE);
                    total += heat;
                    strongest = Math.max(strongest, heat);
                }
            }
        }
        return Math.min(MOST, strongest + (total - strongest) * EXTRA_SHARE) * Config.HEAT_STRENGTH.get();
    }

    /** Soul fire is left out because Prototype: Pain treats it as cold. */
    public static double heatOf(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.SOUL_FIRE || block == Blocks.SOUL_CAMPFIRE) return 0.0;
        if (state.getFluidState().is(Fluids.LAVA) || state.getFluidState().is(Fluids.FLOWING_LAVA)) return 20.0;
        if (block == Blocks.LAVA_CAULDRON) return 16.0;
        // Before BURNT's tags, which count every campfire as burning, even unlit ones.
        boolean on = isOn(state);
        if (block instanceof CampfireBlock) return on ? 18.0 : 0.0;
        if (block instanceof AbstractFurnaceBlock) return on ? 15.0 : 0.0;
        if (block instanceof BaseFireBlock || state.is(BURNT_ACTIVE_FIRE)) return 14.0;
        if (block == Blocks.MAGMA_BLOCK || state.is(BURNT_ON_FIRE)) return 10.0;
        if (block == Blocks.TORCH || block == Blocks.WALL_TORCH || block == Blocks.LANTERN) return 2.0;
        if (state.is(EXTRA)) return on || !hasSwitch(state) ? 14.0 : 0.0;
        if (on) {
            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
            if (id != null && !id.getPath().contains("soul") && HEATER_NAMES.stream().anyMatch(id.getPath()::contains)) return 14.0;
        }
        return 0.0;
    }

    private static boolean isSwitch(Property<?> property) {
        return property instanceof BooleanProperty && (property == BlockStateProperties.LIT
                || property.getName().equals("lit") || property.getName().equals("active")
                || property.getName().equals("burning") || property.getName().equals("on"));
    }

    private static boolean hasSwitch(BlockState state) {
        return state.getProperties().stream().anyMatch(HeatSources::isSwitch);
    }

    private static boolean isOn(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (isSwitch(property) && (Boolean) state.getValue(property)) return true;
        }
        return false;
    }

    private HeatSources() {}
}
