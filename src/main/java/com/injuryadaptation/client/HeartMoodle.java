package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.wounds.Wounds;
import java.util.List;
import java.util.Locale;
import net.adinvas.prototype_pain.client.moodles.AbstractMoodleVisual;
import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** How far fibrillation has got. */
public class HeartMoodle extends AbstractMoodleVisual {
    private Heart.Stage stage = Heart.Stage.NORMAL;

    private static Heart.Stage stage(Player player) {
        return Wounds.health(player).map(Heart::stage).orElse(Heart.Stage.NORMAL);
    }

    @Override
    public MoodleStatus calculateStatus(Player target) {
        stage = stage(target);
        return switch (stage) {
            case NORMAL -> MoodleStatus.NONE;
            case FLUTTERING -> MoodleStatus.LIGHT;
            case FIBRILLATING -> MoodleStatus.NORMAL;
            case QUIVERING -> MoodleStatus.HEAVY;
            case FAILING, FLATLINE -> MoodleStatus.CRITICAL;
        };
    }

    @Override
    public ResourceLocation renderIcon(GuiGraphics graphics, float partialTicks, int x, int y) {
        ResourceLocation icon = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/gui/moodles/heart_" + Math.max(1, stage.ordinal()) + ".png");
        graphics.blit(icon, x, y, 0, 0, 16, 16, 16, 16);
        return icon;
    }

    @Override
    public List<Component> getTooltip(Player target) {
        String key = "gui.injury_adaptation.heart." + stage(target).name().toLowerCase(Locale.ROOT);
        return List.of(Component.translatable(key).withStyle(ChatFormatting.GOLD), Component.translatable(key + ".text").withStyle(ChatFormatting.GRAY));
    }
}
