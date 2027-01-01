package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.wounds.Wounds;
import java.util.ArrayList;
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
    private float pace = 1;

    private static Heart.Stage stage(Player player) {
        return Wounds.health(player).map(Heart::stage).orElse(Heart.Stage.NORMAL);
    }

    private static float pace(Player player) {
        return Wounds.health(player).map(health -> Heart.pace(health.getTemperature())).orElse(1.0F);
    }

    @Override
    public MoodleStatus calculateStatus(Player target) {
        stage = stage(target);
        pace = pace(target);
        return switch (stage) {
            // The cold slows it down first.
            case NORMAL -> pace >= 1 ? MoodleStatus.NONE : pace > 0.8F ? MoodleStatus.LIGHT : pace > 0.6F ? MoodleStatus.NORMAL
                    : pace > 0.4F ? MoodleStatus.HEAVY : MoodleStatus.CRITICAL;
            case FLUTTERING -> MoodleStatus.LIGHT;
            case FIBRILLATING -> MoodleStatus.NORMAL;
            case QUIVERING -> MoodleStatus.HEAVY;
            case FAILING, FLATLINE -> MoodleStatus.CRITICAL;
        };
    }

    @Override
    public ResourceLocation renderIcon(GuiGraphics graphics, float partialTicks, int x, int y) {
        boolean cold = stage == Heart.Stage.NORMAL;
        int picture = cold ? 1 + Math.min(3, (int) ((1 - pace) * 5)) : stage.ordinal();
        ResourceLocation icon = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/gui/moodles/heart_" + (cold ? "cold_" : "") + picture + ".png");
        graphics.blit(icon, x, y, 0, 0, 16, 16, 16, 16);
        return icon;
    }

    @Override
    public List<Component> getTooltip(Player target) {
        String key = "gui.injury_adaptation.heart." + (stage(target) == Heart.Stage.NORMAL ? "slowing" : stage(target).name().toLowerCase(Locale.ROOT));
        Heart.Cause cause = Wounds.health(target).map(Heart::cause).orElse(Heart.Cause.NONE);
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(key).withStyle(ChatFormatting.GOLD), Component.translatable(key + ".text").withStyle(ChatFormatting.GRAY)));
        if (stage(target) != Heart.Stage.NORMAL) {
            lines.add(Component.translatable("gui.injury_adaptation.heart.cause." + cause.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
