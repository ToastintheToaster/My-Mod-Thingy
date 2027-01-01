package com.injuryadaptation;

import com.injuryadaptation.client.sound.SoundConfig;
import com.injuryadaptation.compat.Ragdolls;
import com.injuryadaptation.fnp.AmmoDispensing;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(InjuryAdaptation.MOD_ID)
public class InjuryAdaptation {
    public static final String MOD_ID = "injury_adaptation";

    public InjuryAdaptation() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        // The spec is loaded only on the player's side.
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SoundConfig.SPEC));
        Registry.register(FMLJavaModLoadingContext.get().getModEventBus());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::commonSetup);
        Network.register();
        Network.registerMore();
        Network.registerHeart();
        Network.registerLedges();
        Network.registerBodies();
        Network.registerZombies();
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(AmmoDispensing::register);
        event.enqueueWork(Ragdolls::register);
    }
}
