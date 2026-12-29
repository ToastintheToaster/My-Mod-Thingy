package com.injuryadaptation.client;

import com.injuryadaptation.PainBridge;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.minecraft.world.entity.player.Player;

/**
 * The player's own health menu, opened while unconscious. The normal menu closes itself
 * at very low consciousness; this one ignores that but still closes by key or on death.
 */
public class UnconsciousHealthScreen extends HealthScreen {
    private final Player viewer;
    private boolean ticking;

    public UnconsciousHealthScreen(Player viewer) {
        super(viewer.getUUID());
        this.viewer = viewer;
    }

    @Override
    public void tick() {
        ticking = true;
        try {
            super.tick();
        } finally {
            ticking = false;
        }
    }

    @Override
    public void onClose() {
        if (ticking && viewer.isAlive() && PainBridge.isUnconscious(viewer)) return;
        super.onClose();
    }
}
