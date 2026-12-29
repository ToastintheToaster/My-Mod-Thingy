package com.injuryadaptation;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MIN_ARM_SPEED;
    public static final ForgeConfigSpec.IntValue PROGRESS_EXPIRY_MINUTES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MIN_ARM_SPEED = b
                .comment("Mining speed multiplier when the working arm has no muscle health left. 1.0 disables the penalty.")
                .defineInRange("minArmMiningSpeed", 0.15, 0.01, 1.0);
        PROGRESS_EXPIRY_MINUTES = b
                .comment("Minutes before saved mining progress is forgotten. 0 keeps it until the server restarts.")
                .defineInRange("miningProgressExpiryMinutes", 0, 0, 10080);
        SPEC = b.build();
    }

    private Config() {}
}
