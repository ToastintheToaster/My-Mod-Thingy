package com.injuryadaptation;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MIN_ARM_SPEED;
    public static final ForgeConfigSpec.IntValue PROGRESS_EXPIRY_MINUTES;
    public static final ForgeConfigSpec.DoubleValue SWIM_PENALTY;
    public static final ForgeConfigSpec.DoubleValue SKELETON_GUN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue PILLAGER_GUN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue MOB_GUN_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue SMOKE_BLOCKS_BREATHING;
    public static final ForgeConfigSpec.DoubleValue HEAT_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue HEAT_LIMIT;
    public static final ForgeConfigSpec.DoubleValue BURN_RATE;
    public static final ForgeConfigSpec.DoubleValue FROSTBITE_RATE;
    public static final ForgeConfigSpec.DoubleValue BRAIN_EPISODE_RATE;
    public static final ForgeConfigSpec.BooleanValue RAGDOLLS;
    public static final ForgeConfigSpec.DoubleValue RAGDOLL_DAMAGE;
    public static final ForgeConfigSpec.IntValue RAGDOLL_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue RAGDOLL_FALL_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue LIMB_FALLS;
    public static final ForgeConfigSpec.BooleanValue FALLS_DROP_ITEMS;
    public static final ForgeConfigSpec.DoubleValue FEAR;
    public static final ForgeConfigSpec.BooleanValue BLOOD_DRIPS;
    public static final ForgeConfigSpec.IntValue FIBRILLATION_SECONDS;
    public static final ForgeConfigSpec.DoubleValue FIBRILLATION_BLOOD;
    public static final ForgeConfigSpec.IntValue WOOD_STRENGTH;
    public static final ForgeConfigSpec.IntValue IRON_STRENGTH;
    public static final ForgeConfigSpec.IntValue NETHERITE_STRENGTH;

    public static final ForgeConfigSpec.BooleanValue PROSTHETIC_WEAR;
    public static final ForgeConfigSpec.DoubleValue UNSTEADY_AIM;
    public static final ForgeConfigSpec.BooleanValue STARTER_BANDAGE;
    public static final ForgeConfigSpec.BooleanValue ZOMBIE_LEGS;
    public static final ForgeConfigSpec.DoubleValue ZOMBIE_LEG_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CRAWLER_CHANCE;
    public static final ForgeConfigSpec.BooleanValue ZOMBIES_BREAK_IN;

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
        SKELETON_GUN_CHANCE = b
                .comment("Chance for a new skeleton or stray to carry a Flint'N'Powder gun instead of a bow. Needs that mod.")
                .defineInRange("skeletonGunChance", 0.15, 0.0, 1.0);
        PILLAGER_GUN_CHANCE = b
                .comment("The same for pillagers and their crossbows.")
                .defineInRange("pillagerGunChance", 0.25, 0.0, 1.0);
        MOB_GUN_DAMAGE = b
                .comment("Damage of guns fired by those mobs, compared with a player firing the same bullet.")
                .defineInRange("mobGunDamage", 0.4, 0.05, 2.0);
        SMOKE_BLOCKS_BREATHING = b
                .comment("BURNT's smoke stops players breathing, like being underwater. Gas masks protect.")
                .define("smokeBlocksBreathing", true);
        HEAT_STRENGTH = b
                .comment("How strongly campfires, lit furnaces, fire and similar warm their surroundings. 0 turns it off.")
                .defineInRange("heatSourceStrength", 1.0, 0.0, 5.0);
        HEAT_LIMIT = b
                .comment("Heat sources only warm the surroundings up to this temperature in Celsius. Healthy is 36.6.")
                .defineInRange("heatSourceLimit", 38.0, 20.0, 44.0);
        BURN_RATE = b
                .comment("How quickly fire causes burns and cold causes frostbite. 0 turns that injury off.")
                .defineInRange("burnRate", 1.0, 0.0, 10.0);
        FROSTBITE_RATE = b.defineInRange("frostbiteRate", 1.0, 0.0, 10.0);
        BRAIN_EPISODE_RATE = b
                .comment("How often brain damage causes white flashes and collapses. 2 is twice as often, 0 turns them off.")
                .defineInRange("brainEpisodeRate", 1.0, 0.0, 20.0);
        RAGDOLLS = b
                .comment("Go limp from heavy hits, falls and passing out. Needs Ragdollified and Ragdollified Reactions.")
                .define("ragdolls", true);
        RAGDOLL_DAMAGE = b
                .comment("Damage taken within half a second that knocks you over. 2 is one heart.")
                .defineInRange("ragdollDamage", 7.0, 1.0, 100.0);
        RAGDOLL_COOLDOWN = b
                .comment("Seconds before another heavy hit can knock you over. Falls, explosions and passing out ignore this.")
                .defineInRange("ragdollCooldown", 15, 0, 600);
        RAGDOLL_FALL_DAMAGE = b
                .comment("Fall damage that knocks you over.")
                .defineInRange("ragdollFallDamage", 3.0, 0.5, 100.0);
        LIMB_FALLS = b
                .comment("Long falls make you tumble, and hurt the part of the body that lands first. Needs the same mods as ragdolls.")
                .define("fallsHurtWhatLands", true);
        FALLS_DROP_ITEMS = b
                .comment("Hard falls can knock held items out of the hands, more easily with an injured arm.")
                .define("fallsDropItems", true);
        FEAR = b
                .comment("How easily you get frightened. 0 turns fear off.")
                .defineInRange("fear", 1.0, 0.0, 5.0);
        BLOOD_DRIPS = b
                .comment("Bleeding players drip blood, more the worse it is.")
                .define("bloodDrips", true);
        FIBRILLATION_SECONDS = b
                .comment("Seconds from the start of fibrillation to a flatline. 0 turns fibrillation off.")
                .defineInRange("fibrillationSeconds", 60, 0, 3600);
        FIBRILLATION_BLOOD = b
                .comment("Liters of blood at which the heart starts to fibrillate. Healthy is 5.")
                .defineInRange("fibrillationBlood", 3.0, 0.0, 5.0);
        PROSTHETIC_WEAR = b
                .comment("Prosthetics get damaged by hits, and fall off when they break.")
                .define("prostheticsBreak", true);
        UNSTEADY_AIM = b
                .comment("How badly injured arms and hands affect aiming with guns, bows and anything thrown. 0 turns it off.")
                .defineInRange("unsteadyAim", 1.0, 0.0, 5.0);
        STARTER_BANDAGE = b
                .comment("New players start with one bandage.")
                .define("starterBandage", true);
        ZOMBIE_LEGS = b
                .comment("Hits to a zombie's legs can make it limp or crawl.")
                .define("zombieLegInjuries", true);
        ZOMBIE_LEG_CHANCE = b
                .comment("How easily that happens. 2 is twice as often.")
                .defineInRange("zombieLegInjuryRate", 1.0, 0.0, 20.0);
        CRAWLER_CHANCE = b
                .comment("Chance for a new zombie, husk, drowned or zombie villager to have no legs.")
                .defineInRange("crawlingZombieChance", 0.08, 0.0, 1.0);
        ZOMBIES_BREAK_IN = b
                .comment("Two or more zombies break any door except iron ones, and they see and break through glass except tinted glass.")
                .define("zombiesBreakIn", true);
        SPEC = b.build();
    }

    private Config() {}
}
