package com.injuryadaptation.prosthetic;

import com.injuryadaptation.Config;

public enum ProstheticTier {
    WOOD, IRON, NETHERITE;

    /** Stands in for the limb's muscle health, 0 to 100. */
    public float strength() {
        return switch (this) {
            case WOOD -> Config.WOOD_STRENGTH.get();
            case IRON -> Config.IRON_STRENGTH.get();
            case NETHERITE -> Config.NETHERITE_STRENGTH.get();
        };
    }
}
