package com.injuryadaptation;

import com.injuryadaptation.heart.DefibrillatorItem;
import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.ProstheticTier;
import com.injuryadaptation.prosthetic.WoodenProstheticRecipe;
import com.injuryadaptation.rope.RopeEntity;
import com.injuryadaptation.rope.RopeItem;
import com.injuryadaptation.rope.ThrownRope;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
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

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, InjuryAdaptation.MOD_ID);

    public static final RegistryObject<ProstheticItem> WOODEN = ITEMS.register("wooden_prosthetic",
            () -> new ProstheticItem(ProstheticTier.WOOD, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<ProstheticItem> IRON = ITEMS.register("iron_prosthetic",
            () -> new ProstheticItem(ProstheticTier.IRON, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<ProstheticItem> NETHERITE = ITEMS.register("netherite_prosthetic",
            () -> new ProstheticItem(ProstheticTier.NETHERITE, new Item.Properties().stacksTo(1).fireResistant()));

    public static final RegistryObject<RecipeSerializer<WoodenProstheticRecipe>> WOODEN_PROSTHETIC_RECIPE =
            RECIPES.register("wooden_prosthetic", WoodenProstheticRecipe.Serializer::new);

    public static final RegistryObject<RopeItem> ROPE = ITEMS.register("climbing_rope",
            () -> new RopeItem(new Item.Properties().durability(RopeItem.USES).setNoRepair()));
    public static final RegistryObject<EntityType<RopeEntity>> HANGING_ROPE = ENTITIES.register("hanging_rope",
            () -> EntityType.Builder.<RopeEntity>of(RopeEntity::new, MobCategory.MISC).sized(0.2F, 0.2F).fireImmune()
                    .clientTrackingRange(10).updateInterval(20).build("hanging_rope"));
    public static final RegistryObject<EntityType<ThrownRope>> THROWN_ROPE = ENTITIES.register("thrown_rope",
            () -> EntityType.Builder.<ThrownRope>of(ThrownRope::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(2).build("thrown_rope"));

    public static final RegistryObject<DefibrillatorItem> DEFIBRILLATOR = ITEMS.register("defibrillator",
            () -> new DefibrillatorItem(new Item.Properties().durability(DefibrillatorItem.CHARGES).setNoRepair()));

    public static final RegistryObject<com.injuryadaptation.wounds.FacialReconstructorItem> FACIAL_RECONSTRUCTOR = ITEMS.register("facial_reconstructor",
            () -> new com.injuryadaptation.wounds.FacialReconstructorItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<com.injuryadaptation.fnp.ArmedPillagerEgg> ARMED_PILLAGER_EGG = ITEMS.register("armed_pillager_spawn_egg",
            () -> new com.injuryadaptation.fnp.ArmedPillagerEgg(new Item.Properties()));

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, InjuryAdaptation.MOD_ID);
    public static final RegistryObject<SimpleParticleType> BLOOD_DROP = PARTICLES.register("blood_drop", () -> new SimpleParticleType(false));

    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, InjuryAdaptation.MOD_ID);
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> FLATLINE = SOUNDS.register("flatline",
            () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(InjuryAdaptation.MOD_ID, "flatline")));

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        RECIPES.register(modBus);
        modBus.addListener(Registry::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(WOODEN);
            event.accept(IRON);
            event.accept(NETHERITE);
            event.accept(ROPE);
            event.accept(DEFIBRILLATOR);
            event.accept(FACIAL_RECONSTRUCTOR);
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) com.injuryadaptation.fnp.ArmedPillagerEgg.all().forEach(event::accept);
    }

    private Registry() {}
}
