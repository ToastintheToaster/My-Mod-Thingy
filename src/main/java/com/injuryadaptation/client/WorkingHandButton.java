package com.injuryadaptation.client;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** Uses Prototype: Pain's own button texture, looked up from its jar while the game runs. */
public class WorkingHandButton extends AbstractWidget {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("prototype_pain", "textures/gui/button.png");

    private final HealthScreen screen;

    public WorkingHandButton(HealthScreen screen, int x, int y) {
        super(x, y, 128, 16, Component.empty());
        this.screen = screen;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Player player = Minecraft.getInstance().player;
        // BGmode: the menu is only the backdrop of a treatment minigame.
        if (player == null || screen.BGmode) return;
        setMessage(Component.translatable(player.getMainArm() == HumanoidArm.LEFT
                ? "gui.injury_adaptation.working_hand.left"
                : "gui.injury_adaptation.working_hand.right"));
        int color = PainBridge.isUnconscious(player) ? 0xFF777777 : 0xFFFFFFFF;
        graphics.blit(TEXTURE, getX(), getY(), 0, 0, width, height, width, height);
        graphics.drawCenteredString(Minecraft.getInstance().font, getMessage(),
                getX() + width / 2, getY() + height / 2 - 2, color);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (!screen.BGmode) Network.requestSwitch();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
