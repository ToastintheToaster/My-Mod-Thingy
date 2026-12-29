package com.injuryadaptation;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(InjuryAdaptation.MOD_ID)
public class InjuryAdaptation {
    public static final String MOD_ID = "injury_adaptation";

    public InjuryAdaptation() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Network.register();
    }
}
