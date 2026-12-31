package com.injuryadaptation.client;

import com.injuryadaptation.client.face.FearFacePainter;
import com.injuryadaptation.client.face.FearFaces;
import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.wounds.Wounds;
import java.util.List;
import net.adinvas.prototype_pain.client.moodles.AbstractMoodleVisual;
import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** The player's own face, more frightened at every stage. */
public class FearMoodle extends AbstractMoodleVisual {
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
        Fear.Stage now = Fear.Stage.values()[stage];
        // Only your own faces can be changed.
        boolean own = player == Minecraft.getInstance().player;
        FearFacePainter.draw(graphics, skin, now, own ? FearFaces.custom(now) : null, x + 3, y + 3, 1);
        return skin;
    }

    @Override
    public List<Component> getTooltip(Player target) {
        String key = "gui.injury_adaptation.fear." + stage(target).name().toLowerCase(java.util.Locale.ROOT);
        return List.of(Component.translatable(key), Component.translatable(key + ".text").withStyle(ChatFormatting.GRAY));
    }
}
