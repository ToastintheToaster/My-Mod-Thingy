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

    public static final ForgeConfigSpec.DoubleValue GAS_CAVE_IN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue HAZARDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        VERTICAL_VIEW = b.comment("How many blocks up and down are drawn while underground. Lower is faster.")
                .defineInRange("verticalViewDistance", 80, 32, 576);
        FROST_EFFECTS = b.comment("Snowflakes and pale fog in the frozen layer.").define("frostEffects", true);
        SHAKE = b.comment("How strongly the view shakes during a cave-in. 0 turns it off.").defineInRange("screenShake", 1.0, 0.0, 3.0);
        CLIENT = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        CAVE_INS = c.comment("Shaking ground and falling rocks in caves.").define("caveIns", true);
        RANDOM_MINUTES = c.comment("Minutes spent in caves, on average, between cave-ins that start on their own. 0 for never.")
                .defineInRange("randomCaveInMinutes", 20, 0, 10000);
        EXPLOSION_CHANCE = c.comment("Chance that a creeper or TNT going off in a cave starts one.").defineInRange("explosionCaveInChance", 0.35, 0.0, 1.0);
        CAVE_IN_DAMAGE = c.comment("Multiplies the damage of falling rocks.").defineInRange("fallingRockDamage", 1.0, 0.0, 10.0);
        GAS_CAVE_IN_CHANCE = c.comment("Chance that exploding gas starts a cave-in.").defineInRange("gasCaveInChance", 0.08, 0.0, 1.0);
        HAZARDS = c.comment("How much gas and thin ice new chunks get, compared to normal. 0 for none.").defineInRange("gasAndThinIce", 1.0, 0.0, 1.0);
        COMMON = c.build();
    }

    private Config() {}
}
