package com.deeperslate;

import com.deeperslate.client.OreSprites;
import com.deeperslate.hazard.CrateBlock;
import com.deeperslate.hazard.FallingRock;
import com.deeperslate.hazard.GasBlock;
import com.deeperslate.hazard.HeavyGravelBlock;
import com.deeperslate.hazard.SnuffedTorches;
import com.deeperslate.hazard.SpikeBlock;
import com.deeperslate.hazard.SuspiciousBlock;
import com.deeperslate.hazard.ThinIceBlock;
import com.deeperslate.monster.Reacher;
import com.deeperslate.monster.ReacherEgg;
import com.deeperslate.trap.JawTrapBlock;
import com.deeperslate.trap.SwingingLogBlock;
import com.deeperslate.trap.SwingingLogEntity;
import com.deeperslate.trap.TriplineBlock;
import com.deeperslate.trap.TriplineEntity;
import com.deeperslate.world.CrateFeature;
import com.deeperslate.world.DeepMineshaft;
import com.deeperslate.world.FrostFeature;
import com.deeperslate.world.HazardFeature;
import com.deeperslate.world.Ruin;
import com.deeperslate.world.RuinPiece;
import com.deeperslate.world.SpikeFeature;
import com.deeperslate.world.TimberFeature;
import com.deeperslate.world.VeinFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Deeperslate.ID)
public class Deeperslate {
    public static final String ID = "deeperslate";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final List<RegistryObject<Block>> ALL = new ArrayList<>();

    public static final RegistryObject<Block> CRATE = block("supply_crate", () -> new CrateBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1.0F, 3.0F).sound(SoundType.WOOD).noLootTable()
                    .isValidSpawn((state, level, pos, entity) -> false)));
    public static final RegistryObject<Block> DEEPERSLATE = block("deeperslate", () -> new RotatedPillarBlock(stone(6.0F, SoundType.DEEPSLATE)));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> FROST = FEATURES.register("frost", FrostFeature::new);

    public static final RegistryObject<Block> SUSPICIOUS = block("suspicious_deeperslate", () -> new SuspiciousBlock(stone(4.5F, SoundType.DEEPSLATE)));
    public static final RegistryObject<Block> GRAVEL = block("deeperslate_gravel", () -> new HeavyGravelBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.8F).sound(SoundType.GRAVEL)));
    public static final RegistryObject<Block> SPIKE = block("deeperslate_spike", () -> new SpikeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F, 3.0F).sound(SoundType.POINTED_DRIPSTONE)
                    .noOcclusion().forceSolidOn().pushReaction(PushReaction.DESTROY).isRedstoneConductor((s, l, p) -> false)));
    // Counts as air, so that everything else, from caves to building, treats it that way.
    public static final RegistryObject<Block> GAS = block("cave_gas", () -> new GasBlock(
            BlockBehaviour.Properties.of().replaceable().noCollission().noOcclusion().noLootTable().air()));
    public static final RegistryObject<Block> THIN_ICE = block("thin_ice", () -> new ThinIceBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(0.2F).friction(0.98F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .pushReaction(PushReaction.DESTROY).isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)));
    public static final RegistryObject<CrateFeature> CRATES = FEATURES.register("crates", CrateFeature::new);
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> HAZARDS = FEATURES.register("hazards", HazardFeature::new);
    public static final RegistryObject<Block> ANCIENT_LOG = block("ancient_log", () -> new RotatedPillarBlock(wood()));
    public static final RegistryObject<Block> ANCIENT_PLANKS = block("ancient_planks", () -> new Block(wood()));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> TIMBER = FEATURES.register("timber", TimberFeature::new);
    public static final RegistryObject<Block> COBBLED;
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> VEIN = FEATURES.register("vein", VeinFeature::new);
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> SPIKES = FEATURES.register("spikes", SpikeFeature::new);
    public static final RegistryObject<EntityType<FallingRock>> FALLING_ROCK = ENTITIES.register("falling_rock",
            () -> EntityType.Builder.<FallingRock>of(FallingRock::new, MobCategory.MISC).sized(0.96F, 0.96F).noSave().noSummon()
                    .clientTrackingRange(6).updateInterval(4).build("falling_rock"));

    public static final RegistryObject<EntityType<Reacher>> REACHER = ENTITIES.register("reacher",
            () -> EntityType.Builder.of(Reacher::new, MobCategory.MONSTER).sized(0.95F, 1.1F).clientTrackingRange(8).updateInterval(2).build("reacher"));
    public static final RegistryObject<Item> REACHER_EGG = ITEMS.register("reacher_spawn_egg", () -> new ReacherEgg(REACHER, 0xB9AFA6, 0x6E1F22, new Item.Properties()));

    public static final RegistryObject<Block> JAW_TRAP = block("jaw_trap", () -> new JawTrapBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F).requiresCorrectToolForDrops().sound(SoundType.CHAIN).noCollission().noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Block> TRIPLINE = block("tripline_charge", () -> new TriplineBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.WOOD).noCollission().noOcclusion().noLootTable()
                    .pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Block> SWINGING_LOG = block("swinging_log", () -> new SwingingLogBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F).requiresCorrectToolForDrops().sound(SoundType.CHAIN).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<Block> SNUFFED_TORCH = BLOCKS.register("snuffed_torch", () -> new SnuffedTorches.Standing(snuffed()));
    public static final RegistryObject<Block> SNUFFED_WALL_TORCH = BLOCKS.register("snuffed_wall_torch", () -> new SnuffedTorches.OnWall(snuffed()));
    public static final RegistryObject<BlockEntityType<TriplineEntity>> TRIPLINE_ENTITY = BLOCK_ENTITIES.register("tripline_charge",
            () -> BlockEntityType.Builder.of(TriplineEntity::new, TRIPLINE.get()).build(null));
    public static final RegistryObject<BlockEntityType<SwingingLogEntity>> SWINGING_LOG_ENTITY = BLOCK_ENTITIES.register("swinging_log",
            () -> BlockEntityType.Builder.of(SwingingLogEntity::new, SWINGING_LOG.get()).build(null));

    public static final RegistryObject<SoundEvent> REACHER_SCREAM = sound("reacher_scream");
    public static final RegistryObject<SoundEvent> REACHER_GRAB = sound("reacher_grab");
    public static final RegistryObject<SoundEvent> REACHER_CLICK = sound("reacher_click");
    public static final RegistryObject<SoundEvent> REACHER_STEP = sound("reacher_step");
    public static final RegistryObject<SoundEvent> REACHER_HURT = sound("reacher_hurt");
    /** Silent now, kept because worlds remember it. */
    public static final RegistryObject<SoundEvent> HUSH = sound("hush");
    public static final RegistryObject<SoundEvent> JAWS_SNAP = sound("jaws_snap");
    public static final RegistryObject<SoundEvent> LOG_CREAK = sound("log_creak");

    public static final RegistryObject<StructureType<Ruin>> RUIN = STRUCTURES.register("ruin", () -> () -> Ruin.CODEC);
    public static final RegistryObject<StructurePieceType> RUIN_PIECE = PIECES.register("ruin",
            () -> (StructurePieceType.ContextlessType) RuinPiece::new);
    public static final RegistryObject<StructureType<DeepMineshaft>> DEEP_MINESHAFT = STRUCTURES.register("deep_mineshaft", () -> () -> DeepMineshaft.CODEC);

    static {
        COBBLED = family("cobbled_deeperslate", SoundType.DEEPSLATE);
        family("polished_deeperslate", SoundType.POLISHED_DEEPSLATE);
        family("deeperslate_brick", "deeperslate_bricks", SoundType.DEEPSLATE_BRICKS);
        block("cracked_deeperslate_bricks", () -> new Block(stone(6.5F, SoundType.DEEPSLATE_BRICKS)));
        family("deeperslate_tile", "deeperslate_tiles", SoundType.DEEPSLATE_TILES);
        block("cracked_deeperslate_tiles", () -> new Block(stone(6.5F, SoundType.DEEPSLATE_TILES)));
        block("chiseled_deeperslate", () -> new Block(stone(6.5F, SoundType.DEEPSLATE_BRICKS)));
        ore("copper", 0, 0);
        ore("iron", 0, 0);
        ore("gold", 0, 0);
        block("deeperslate_redstone_ore", () -> new RedStoneOreBlock(stone(7.5F, SoundType.DEEPSLATE).randomTicks()
                .lightLevel(s -> s.getValue(RedStoneOreBlock.LIT) ? 9 : 0)));
        ore("lapis", 2, 5);
        ore("diamond", 3, 7);
        ore("emerald", 3, 7);
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.deeperslate"))
                .icon(() -> DEEPERSLATE.get().asItem().getDefaultInstance())
                .displayItems((params, out) -> {
                    ALL.forEach(b -> out.accept(b.get()));
                    out.accept(REACHER_EGG.get());
                }).build());
    }

    public Deeperslate() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> OreSprites::register);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        TABS.register(bus);
        ENTITIES.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
        BLOCK_ENTITIES.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(REACHER.get(), Reacher.attributes().build()));
        bus.addListener((SpawnPlacementRegisterEvent event) -> event.register(REACHER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Reacher::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE));
        Network.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.CLIENT);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.COMMON);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava();
    }

    private static BlockBehaviour.Properties snuffed() {
        return BlockBehaviour.Properties.of().noCollission().instabreak().sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties stone(float hardness, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops()
                .strength(hardness, 6.0F).sound(sound);
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> block) {
        RegistryObject<Block> made = BLOCKS.register(name, block);
        ITEMS.register(name, () -> new BlockItem(made.get(), new Item.Properties()));
        ALL.add(made);
        return made;
    }

    private static void ore(String name, int minXp, int maxXp) {
        block("deeperslate_" + name + "_ore", () -> new DropExperienceBlock(stone(7.5F, SoundType.DEEPSLATE), UniformInt.of(minXp, maxXp)));
    }

    private static RegistryObject<Block> family(String name, SoundType sound) {
        return family(name, name, sound);
    }

    private static RegistryObject<Block> family(String name, String full, SoundType sound) {
        RegistryObject<Block> base = block(full, () -> new Block(stone(6.5F, sound)));
        block(name + "_stairs", () -> new StairBlock(() -> base.get().defaultBlockState(), stone(6.5F, sound)));
        block(name + "_slab", () -> new SlabBlock(stone(6.5F, sound)));
        block(name + "_wall", () -> new WallBlock(stone(6.5F, sound).forceSolidOn()));
        return base;
    }
}
