package com.deeperslate.client;

import com.deeperslate.Config;
import com.deeperslate.world.Depths;

public final class DepthCulling {
    private DepthCulling() {}

    /** Only the underground is limited; above the deepslate you still see mountains from top to bottom. */
    public static boolean hidden(int cameraY, int sectionY) {
        int sectionTop = sectionY + 16;
        if (cameraY >= Depths.DEEPSLATE_TOP && sectionTop > Depths.DEEPSLATE_TOP) return false;
        int gap = cameraY > sectionTop ? cameraY - sectionTop : sectionY - cameraY;
        return gap > Config.VERTICAL_VIEW.get();
    }
}
