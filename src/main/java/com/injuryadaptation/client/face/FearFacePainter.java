package com.injuryadaptation.client.face;

import com.injuryadaptation.mind.Fear;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Draws a frightened face: the skin, drained of blood, with an expression and cold sweat on top. */
public final class FearFacePainter {
    /** The face is ten pixels wide, so one of its own pixels is this wide. */
    private static final float PIXEL = 10 / 8.0F;

    private FearFacePainter() {}

    public static void draw(GuiGraphics graphics, ResourceLocation skin, Fear.Stage stage, @Nullable FearFaces.Face custom, float x, float y, float scale) {
        long time = Util.getMillis();
        int level = stage.ordinal();
        var pose = graphics.pose();
        pose.pushPose();
        float shiver = level < 2 ? 0 : (level - 1) * 0.22F;
        pose.translate(x + Math.sin(time / 27.0) * shiver, y + Math.cos(time / 19.0) * shiver * 0.6, 0);
        pose.scale(scale, scale, 1);
        PlayerFaceRenderer.draw(graphics, skin, 0, 0, 10);
        pose.scale(PIXEL, PIXEL, 1);
        graphics.fill(0, 0, 8, 8, level * 0x1A << 24 | 0xD6E4F0);
        if (custom != null) {
            graphics.blit(custom.texture(), 0, 0, 8, 8, 0, 0, custom.size, custom.size, custom.size, custom.size);
        } else {
            // Paranoid eyes keep checking to the sides.
            int[] face = FearFaces.standard(stage, (int) (time / 700 % 3) - 1);
            for (int i = 0; i < face.length; i++) if (face[i] != 0) graphics.fill(i % 8, i / 8, i % 8 + 1, i / 8 + 1, face[i]);
        }
        for (int drop = 0; drop < level - 1; drop++) {
            int fall = (int) ((time / 160 + drop * 5) % 9);
            int side = drop == 0 ? 7 : drop == 1 ? 0 : 6;
            if (fall < 7) graphics.fill(side, fall, side + 1, fall + 1, 0xD070C8F0);
        }
        pose.popPose();
    }
}
