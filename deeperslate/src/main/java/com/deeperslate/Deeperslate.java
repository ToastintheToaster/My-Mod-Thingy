package com.deeperslate;

import com.deeperslate.client.OreSprites;
import com.deeperslate.world.FrostFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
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
    private static final List<RegistryObject<Block>> ALL = new ArrayList<>();

    public static final RegistryObject<Block> DEEPERSLATE = block("deeperslate", () -> new RotatedPillarBlock(stone(6.0F, SoundType.DEEPSLATE)));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> FROST = FEATURES.register("frost", FrostFeature::new);

    static {
        family("cobbled_deeperslate", SoundType.DEEPSLATE);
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
                .displayItems((params, out) -> ALL.forEach(b -> out.accept(b.get()))).build());
    }

    public Deeperslate() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> OreSprites::register);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
        TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.CLIENT);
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

    private static void family(String name, SoundType sound) {
        family(name, name, sound);
    }

    private static void family(String name, String full, SoundType sound) {
        RegistryObject<Block> base = block(full, () -> new Block(stone(6.5F, sound)));
        block(name + "_stairs", () -> new StairBlock(() -> base.get().defaultBlockState(), stone(6.5F, sound)));
        block(name + "_slab", () -> new SlabBlock(stone(6.5F, sound)));
        block(name + "_wall", () -> new WallBlock(stone(6.5F, sound).forceSolidOn()));
    }
}
