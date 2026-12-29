package com.injuryadaptation;

import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.ProstheticTier;
import com.injuryadaptation.prosthetic.WoodenProstheticRecipe;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Registry {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, InjuryAdaptation.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, InjuryAdaptation.MOD_ID);

    public static final RegistryObject<ProstheticItem> WOODEN = ITEMS.register("wooden_prosthetic",
            () -> new ProstheticItem(ProstheticTier.WOOD, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<ProstheticItem> IRON = ITEMS.register("iron_prosthetic",
            () -> new ProstheticItem(ProstheticTier.IRON, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<ProstheticItem> NETHERITE = ITEMS.register("netherite_prosthetic",
            () -> new ProstheticItem(ProstheticTier.NETHERITE, new Item.Properties().stacksTo(1).fireResistant()));

    public static final RegistryObject<RecipeSerializer<WoodenProstheticRecipe>> WOODEN_PROSTHETIC_RECIPE =
            RECIPES.register("wooden_prosthetic", WoodenProstheticRecipe.Serializer::new);

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        RECIPES.register(modBus);
        modBus.addListener(Registry::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(WOODEN);
            event.accept(IRON);
            event.accept(NETHERITE);
        }
    }

    private Registry() {}
}
