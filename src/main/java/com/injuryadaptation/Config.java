package com.injuryadaptation;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MIN_ARM_SPEED;
    public static final ForgeConfigSpec.IntValue PROGRESS_EXPIRY_MINUTES;
    public static final ForgeConfigSpec.DoubleValue SWIM_PENALTY;
    public static final ForgeConfigSpec.IntValue WOOD_STRENGTH;
    public static final ForgeConfigSpec.IntValue IRON_STRENGTH;
    public static final ForgeConfigSpec.IntValue NETHERITE_STRENGTH;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MIN_ARM_SPEED = b
                .comment("Mining speed multiplier when the working arm has no muscle health left. 1.0 disables the penalty.")
                .defineInRange("minArmMiningSpeed", 0.15, 0.01, 1.0);
        PROGRESS_EXPIRY_MINUTES = b
                .comment("Minutes before saved mining progress is forgotten. 0 keeps it until the server restarts.")
                .defineInRange("miningProgressExpiryMinutes", 0, 0, 10080);
        SWIM_PENALTY = b
                .comment("How strongly injured limbs affect swimming. 0 turns it off.")
                .defineInRange("swimmingPenalty", 1.0, 0.0, 1.0);
        WOOD_STRENGTH = b
                .comment("How well each prosthetic works, compared with a healthy limb at 100.")
                .defineInRange("woodenProstheticStrength", 45, 10, 100);
        IRON_STRENGTH = b.defineInRange("ironProstheticStrength", 75, 10, 100);
        NETHERITE_STRENGTH = b.defineInRange("netheriteProstheticStrength", 100, 10, 100);
        SPEC = b.build();
    }

    private Config() {}
}
