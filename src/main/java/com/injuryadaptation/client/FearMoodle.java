package com.injuryadaptation.client;

import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.wounds.Wounds;
import java.util.List;
import net.adinvas.prototype_pain.client.moodles.AbstractMoodleVisual;
import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** The player's own face, more frightened at every stage. */
public class FearMoodle extends AbstractMoodleVisual {
    /** The face is drawn at ten pixels, so one of its own pixels is this wide. */
    private static final float PIXEL = 10 / 8.0F;
    private Player player;

    private static Fear.Stage stage(Player player) {
        return Wounds.health(player).map(Fear::stage).orElse(Fear.Stage.CALM);
    }

    @Override
    public MoodleStatus calculateStatus(Player target) {
        player = target;
        return switch (stage(target)) {
            case CALM -> MoodleStatus.NONE;
            case PARANOID -> MoodleStatus.LIGHT;
            case SCARED -> MoodleStatus.NORMAL;
            case PANICKED -> MoodleStatus.HEAVY;
            case TERRIFIED -> MoodleStatus.CRITICAL;
        };
    }

    @Override
    public ResourceLocation renderIcon(GuiGraphics graphics, float partialTicks, int x, int y) {
        ResourceLocation skin = player instanceof AbstractClientPlayer client ? client.getSkinTextureLocation() : DefaultPlayerSkin.getDefaultSkin();
        int stage = player == null ? 1 : stage(player).ordinal();
        long time = Util.getMillis();
        var pose = graphics.pose();
        pose.pushPose();
        float shiver = stage < 2 ? 0 : (stage - 1) * 0.3F;
        pose.translate(x + 3 + Math.sin(time / 27.0) * shiver, y + 3 + Math.cos(time / 19.0) * shiver * 0.6, 0);
        PlayerFaceRenderer.draw(graphics, skin, 0, 0, 10);
        pose.scale(PIXEL, PIXEL, 1);
        // The blood drains from it.
        graphics.fill(0, 0, 8, 8, stage * 0x1A << 24 | 0xD6E4F0);
        // Eyes that keep checking to the sides, then widen and stare.
        int glance = stage == 1 ? (int) (time / 700 % 3) - 1 : 0;
        for (int eye : new int[] {1, 5}) {
            if (stage >= 3) graphics.fill(eye, 3, eye + 2, 5, 0xFFFFFFFF);
            if (stage == 1) graphics.fill(eye, 4, eye + 2, 5, 0xFFFFFFFF);
            if (stage != 2) graphics.fill(eye == 1 && glance <= 0 || eye == 5 && glance < 0 ? eye : eye + 1, 4,
                    (eye == 1 && glance <= 0 || eye == 5 && glance < 0 ? eye : eye + 1) + 1, 5, 0xFF20181C);
        }
        // The mouth falls open.
        if (stage == 2) graphics.fill(3, 6, 5, 7, 0xFF3A1418);
        if (stage == 3) graphics.fill(3, 6, 5, 8, 0xFF3A1418);
        if (stage == 4) graphics.fill(2, 6, 6, 8, 0xFF2A0C10);
        // Cold sweat.
        for (int drop = 0; drop < stage - 1; drop++) {
            int fall = (int) ((time / 160 + drop * 5) % 9);
            int side = drop == 0 ? 7 : drop == 1 ? 0 : 6;
            if (fall < 7) graphics.fill(side, fall, side + 1, fall + 1, 0xD070C8F0);
        }
        pose.popPose();
        return skin;
    }

    @Override
    public List<Component> getTooltip(Player target) {
        String key = "gui.injury_adaptation.fear." + stage(target).name().toLowerCase(java.util.Locale.ROOT);
        return List.of(Component.translatable(key), Component.translatable(key + ".text").withStyle(ChatFormatting.GRAY));
    }
}
