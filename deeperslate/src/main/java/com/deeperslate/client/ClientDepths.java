package com.deeperslate.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

public final class ClientDepths {
    private ClientDepths() {}

    public static boolean isFlat(Level level) {
        return level instanceof ClientLevel client && client.getLevelData().getHorizonHeight(level) <= level.getMinBuildHeight();
    }
}
