package com.deeperslate.world;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Most of the deep world is Deep Dark, which has no monsters of its own, so only mobs added by other
 * mods would appear. This gives it the usual cave monsters, with strays in the cold.
 */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class CaveSpawns {
    private static final String FLINT_N_POWDER = "flintnpowder";
    // The game checks for the very same entries again later, so they are made once and reused.
    private static List<SpawnerData> cold;
    private static List<SpawnerData> deepslate;

    private CaveSpawns() {}

    // Spiders need more room than the others and often don't fit, hence their high number.
    private static List<SpawnerData> cold() {
        if (cold == null) {
            cold = new ArrayList<>(List.of(
                    new SpawnerData(EntityType.SPIDER, 230, 2, 4),
                    new SpawnerData(EntityType.STRAY, 100, 2, 4),
                    new SpawnerData(EntityType.ZOMBIE, 95, 2, 4),
                    new SpawnerData(EntityType.ZOMBIE_VILLAGER, 5, 1, 1),
                    new SpawnerData(EntityType.CREEPER, 45, 1, 3),
                    new SpawnerData(EntityType.ENDERMAN, 10, 1, 2)));
            if (Config.REACHERS.get() > 0) cold.add(new SpawnerData(Deeperslate.REACHER.get(), Config.REACHERS.get(), 1, 1));
            addCultists(cold, 1);
        }
        return cold;
    }

    private static List<SpawnerData> deepslate() {
        if (deepslate == null) {
            deepslate = new ArrayList<>(List.of(
                    new SpawnerData(EntityType.SPIDER, 230, 2, 4),
                    new SpawnerData(EntityType.SKELETON, 100, 2, 4),
                    new SpawnerData(EntityType.ZOMBIE, 95, 2, 4),
                    new SpawnerData(EntityType.ZOMBIE_VILLAGER, 5, 1, 1),
                    new SpawnerData(EntityType.CREEPER, 80, 1, 3),
                    new SpawnerData(EntityType.ENDERMAN, 10, 1, 2)));
            if (Config.REACHERS.get() > 0) deepslate.add(new SpawnerData(Deeperslate.REACHER.get(), Math.max(1, Config.REACHERS.get() / 4), 1, 1));
            addCultists(deepslate, 0.4);
        }
        return deepslate;
    }

    /** More of them than of any other single monster, without crowding everything else out. */
    private static void addCultists(List<SpawnerData> list, double share) {
        add(list, "cultist", (int) (130 * share), 2, 4);
        add(list, "berserk_cultist", (int) (30 * share), 1, 2);
        add(list, "grand_cultist", (int) (20 * share), 1, 2);
    }

    private static void add(List<SpawnerData> list, String name, int weight, int min, int max) {
        ResourceLocation id = new ResourceLocation(FLINT_N_POWDER, name);
        if (ForgeRegistries.ENTITY_TYPES.containsKey(id)) list.add(new SpawnerData(ForgeRegistries.ENTITY_TYPES.getValue(id), weight, min, max));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        BlockPos pos = event.getPos();
        if (event.getMobCategory() != MobCategory.MONSTER || pos.getY() >= Depths.DEEPSLATE_TOP
                || !(event.getLevel() instanceof ServerLevel level) || !Depths.isDeepWorld(level)) return;
        boolean frozen = pos.getY() < Depths.COLD_TOP;
        if (!frozen) {
            // Caves with their usual monsters are left alone, and ancient cities stay silent.
            if (event.getSpawnerDataList().stream().anyMatch(data -> data.type == EntityType.ZOMBIE)) return;
            if (level.structureManager().getStructureWithPieceAt(pos, BuiltinStructures.ANCIENT_CITY).isValid()) return;
        }
        List<SpawnerData> ours = frozen ? cold() : deepslate();
        // Monsters from other mods keep their place.
        for (SpawnerData data : List.copyOf(event.getSpawnerDataList())) {
            String namespace = ForgeRegistries.ENTITY_TYPES.getKey(data.type).getNamespace();
            if (namespace.equals("minecraft") || namespace.equals(FLINT_N_POWDER)) event.removeSpawnerData(data);
        }
        ours.forEach(event::addSpawnerData);
    }

    /** Strays normally only appear under the open sky. */
    @SubscribeEvent
    public static void onStray(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType() != EntityType.STRAY || event.getDefaultResult() || event.getSpawnType() != MobSpawnType.NATURAL
                || event.getPos().getY() >= Depths.COLD_TOP) return;
        if (Monster.checkMonsterSpawnRules(EntityType.STRAY, event.getLevel(), event.getSpawnType(), event.getPos(), event.getRandom())) {
            event.setResult(Event.Result.ALLOW);
        }
    }
}
