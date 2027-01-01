package com.injuryadaptation.client;

import com.injuryadaptation.Registry;
import com.injuryadaptation.fnp.ArmedPillagerEgg;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.common.MinecraftForge;
import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.adinvas.prototype_pain.client.moodles.MoodleController;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    static final KeyMapping SWITCH_HAND = new KeyMapping("key.injury_adaptation.switch_hand",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.injury_adaptation");

    private static int ticks;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (SWITCH_HAND.consumeClick()) Network.requestSwitch();
        if (++ticks % 200 == 0) ClientState.refreshCracks();
    }

    // In singleplayer these also fire for the server's level, on the server thread; ignore those.
    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) ClientState.forgetChunk(event.getChunk().getPos());
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ClientState.clear();
            LedgeHanging.clear();
            Minecraft.getInstance().execute(WoundSkin::clear);
        }
    }

    @Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(SWITCH_HAND);
            if (CrawlKey.NEEDED) event.register(CrawlKey.CRAWL);
        }

        @SubscribeEvent
        public static void onSetup(FMLClientSetupEvent event) {
            // The Config button in Forge's mod list.
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new OptionsScreen(parent)));
            event.enqueueWork(() -> {
                ZombieLook.findPackModels();
                MoodleController.registerMoodle(new FearMoodle());
                MoodleController.registerMoodle(new HeartMoodle());
                if (ModList.get().isLoaded("ragdollified")) {
                    RagdollImpacts.register();
                    if (ModList.get().isLoaded("entity_model_features")) MinecraftForge.EVENT_BUS.register(PackBodies.class);
                }
            });
        }

        @SubscribeEvent
        public static void onItemColors(RegisterColorHandlersEvent.Item event) {
            event.register(ArmedPillagerEgg::color, Registry.ARMED_PILLAGER_EGG.get());
        }

        private ModBus() {}
    }

    private ClientEvents() {}
}
