package com.deeperslate;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec CLIENT;
    public static final ForgeConfigSpec.IntValue VERTICAL_VIEW;
    public static final ForgeConfigSpec.BooleanValue FROST_EFFECTS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VERTICAL_VIEW = b.comment("How many blocks up and down are drawn while underground. Lower is faster.")
                .defineInRange("verticalViewDistance", 80, 32, 576);
        FROST_EFFECTS = b.comment("Snowflakes and pale fog in the frozen layer.").define("frostEffects", true);
        CLIENT = b.build();
    }

    private Config() {}
}
