package com.injuryadaptation.client.sound;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SoundConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue VOLUME;
    public static final ForgeConfigSpec.BooleanValue WHITE_FLASH;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VOLUME = b.comment("Volume of your own injury sounds. Also adjustable in their menu.")
                .defineInRange("ownSoundVolume", 0.8, 0.0, 1.0);
        WHITE_FLASH = b.comment("Brain damage can flash the screen white. Turn this off if you are sensitive to flashing light; the pixels and sound stay.")
                .define("whiteFlash", true);
        SPEC = b.build();
    }

    private SoundConfig() {}
}
