package com.deeperslate.client;

import com.deeperslate.Config;
import com.deeperslate.world.Depths;
import net.minecraft.core.BlockPos;

public final class DepthCulling {
    private DepthCulling() {}

    private static final int FOG_MARGIN = 24;

    /** True when the frozen layer's fog already covers everything this far away. */
    static boolean fogged;

    public static boolean hidden(BlockPos camera, BlockPos section) {
        if (tooHighOrLow(camera.getY(), section.getY())) return true;
        if (!fogged) return false;
        double x = section.getX() + 8 - camera.getX();
        double z = section.getZ() + 8 - camera.getZ();
        double reach = ClientEvents.FOG_END + FOG_MARGIN;
        return x * x + z * z > reach * reach;
    }

    /** Only the underground is limited; above the deepslate you still see mountains from top to bottom. */
    private static boolean tooHighOrLow(int cameraY, int sectionY) {
        int sectionTop = sectionY + 16;
        if (cameraY >= Depths.DEEPSLATE_TOP && sectionTop > Depths.DEEPSLATE_TOP) return false;
        int gap = cameraY > sectionTop ? cameraY - sectionTop : sectionY - cameraY;
        return gap > Config.VERTICAL_VIEW.get();
    }
}
