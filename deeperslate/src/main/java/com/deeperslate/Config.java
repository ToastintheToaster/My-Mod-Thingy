package com.deeperslate;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec CLIENT;
    public static final ForgeConfigSpec.IntValue VERTICAL_VIEW;
    public static final ForgeConfigSpec.BooleanValue FROST_EFFECTS;

    public static final ForgeConfigSpec.DoubleValue SHAKE;

    public static final ForgeConfigSpec COMMON;
    public static final ForgeConfigSpec.BooleanValue CAVE_INS;
    public static final ForgeConfigSpec.IntValue RANDOM_MINUTES;
    public static final ForgeConfigSpec.DoubleValue EXPLOSION_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CAVE_IN_DAMAGE;

    public static final ForgeConfigSpec.IntValue BLIZZARD_MINUTES;
    public static final ForgeConfigSpec.IntValue HUSH_MINUTES;
    public static final ForgeConfigSpec.IntValue REACHERS;
    public static final ForgeConfigSpec.DoubleValue HAZARDS;
    public static final ForgeConfigSpec.DoubleValue CRATES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VERTICAL_VIEW = b.comment("How many blocks up and down are drawn while underground. Lower is faster.")
                .defineInRange("verticalViewDistance", 80, 32, 576);
        FROST_EFFECTS = b.comment("Snowflakes and pale fog in the frozen layer.").define("frostEffects", true);
        SHAKE = b.comment("How strongly the view shakes during a cave-in. 0 turns it off.").defineInRange("screenShake", 1.0, 0.0, 3.0);
        CLIENT = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        CAVE_INS = c.comment("Shaking ground and falling rocks in unstable areas.").define("caveIns", true);
        // New names, so that files from older versions don't bring the old numbers back.
        RANDOM_MINUTES = c.comment("Minutes spent in unstable areas, on average, before a cave-in starts on its own. 0 for never.")
                .defineInRange("unstableAreaCaveInMinutes", 40, 0, 10000);
        EXPLOSION_CHANCE = c.comment("Chance that a creeper, TNT or gas exploding in an unstable area starts one.")
                .defineInRange("unstableAreaExplosionChance", 0.05, 0.0, 1.0);
        CAVE_IN_DAMAGE = c.comment("Multiplies the damage of falling rocks.").defineInRange("fallingRockDamage", 1.0, 0.0, 10.0);
        BLIZZARD_MINUTES = c.comment("Minutes spent in the frozen layer, on average, between blizzards. 0 for never.")
                .defineInRange("blizzardMinutes", 25, 0, 10000);
        HUSH_MINUTES = c.comment("Minutes spent in the frozen layer, on average, between two times of the Hush. 0 for never.")
                .defineInRange("hushMinutes", 35, 0, 10000);
        REACHERS = c.comment("How often Reachers appear by themselves, next to about 600 for all other monsters together. 0 for never.")
                .defineInRange("reacherSpawnWeight", 7, 0, 1000);
        HAZARDS = c.comment("How much gas and thin ice new chunks get, compared to normal. 0 for none.").defineInRange("gasAndThinIce", 1.0, 0.0, 1.0);
        CRATES = c.comment("How many supply crates new chunks get, compared to normal. 0 for none.").defineInRange("supplyCrates", 1.0, 0.0, 1.0);
        COMMON = c.build();
    }

    private Config() {}
}
