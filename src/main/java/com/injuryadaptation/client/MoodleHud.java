package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.client.sound.SoundConfig;
import java.util.List;
import net.adinvas.prototype_pain.client.moodles.AbstractMoodleVisual;
import net.adinvas.prototype_pain.client.moodles.MoodleController;
import net.adinvas.prototype_pain.client.moodles.OverflowMoodle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Status icons, drawn once everything else is, so no screen effect hides them. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class MoodleHud {
    private static final int STEP = 20;
    private static final int LEFT = 4;
    private static final OverflowMoodle MORE = new OverflowMoodle();

    private MoodleHud() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 700);
        if (SoundConfig.MOODLES_LEFT.get()) {
            column(graphics, event.getPartialTick(), mc.player);
        } else {
            MoodleController.renderOnHud(graphics, event.getPartialTick(), mc.player, graphics.guiWidth(), graphics.guiHeight());
        }
        graphics.pose().popPose();
    }

    private static void column(GuiGraphics graphics, float partialTick, Player player) {
        List<AbstractMoodleVisual> visible = MoodleController.getVisibleMoodles(player);
        int room = Math.max(1, (graphics.guiHeight() - 12) / STEP);
        boolean tooMany = visible.size() > room;
        int shown = tooMany ? room - 1 : visible.size();
        int y = (graphics.guiHeight() - (tooMany ? room : shown) * STEP) / 2 + 2;
        MoodleMotion.sideways = true;
        for (int i = 0; i < shown; i++, y += STEP) visible.get(i).render(player, graphics, partialTick, LEFT, y);
        if (tooMany) {
            MORE.setLeftover(visible.size() - shown);
            MORE.render(player, graphics, partialTick, LEFT, y);
        }
        MoodleMotion.sideways = false;
    }
}
