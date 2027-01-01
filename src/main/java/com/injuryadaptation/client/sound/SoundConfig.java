package com.injuryadaptation.client.sound;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SoundConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue VOLUME;
    public static final ForgeConfigSpec.BooleanValue WHITE_FLASH;

    public static final ForgeConfigSpec.BooleanValue SHOW_INJURIES;

    /** Nothing but the physics of the fall itself moves bodies. */
    public static final ForgeConfigSpec.BooleanValue STILL_BODIES;

    /** Status icons in a column on the left instead of a row at the bottom. */
    public static final ForgeConfigSpec.BooleanValue MOODLES_LEFT;
    public static final ForgeConfigSpec.BooleanValue MOODLES_MOVE;
    public static final ForgeConfigSpec.BooleanValue LEDGES;

    public static final ForgeConfigSpec.BooleanValue FLATLINE_TONE;
    public static final ForgeConfigSpec.BooleanValue MUTE_MUSIC;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VOLUME = b.comment("Volume of your own injury sounds. Also adjustable in their menu.")
                .defineInRange("ownSoundVolume", 0.8, 0.0, 1.0);
        WHITE_FLASH = b.comment("Brain damage can flash the screen white. Turn this off if you are sensitive to flashing light; the pixels and sound stay.")
                .define("whiteFlash", true);
        SHOW_INJURIES = b.comment("Show wounds, blood and bandages on players' bodies.").define("showInjuries", true);
        STILL_BODIES = b.comment("Ragdollified: bodies stay where they fell instead of being pushed along by players walking or lying near them.").define("bodiesStayPut", true);
        MOODLES_LEFT = b.comment("Show status icons in a column on the left side of the screen. Turn off for Prototype: Pain's row at the bottom.").define("moodlesLeft", true);
        MOODLES_MOVE = b.comment("Status icons shake and float with their severity.").define("moodlesMove", true);
        LEDGES = b.comment("Hold use in the air to hang on to a ledge.").define("ledgeHanging", true);
        FLATLINE_TONE = b.comment("A long tone while the heart has stopped.").define("flatlineTone", true);
        MUTE_MUSIC = b.comment("Fade Minecraft's music out while an injury sound plays.").define("muteMusic", true);
        SPEC = b.build();
    }

    private SoundConfig() {}
}
