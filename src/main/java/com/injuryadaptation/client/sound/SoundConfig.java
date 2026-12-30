package com.injuryadaptation.client.sound;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SoundConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VOLUME = b.comment("Volume of your own injury sounds. Also adjustable in their menu.")
                .defineInRange("ownSoundVolume", 0.8, 0.0, 1.0);
        SPEC = b.build();
    }

    private SoundConfig() {}
}
