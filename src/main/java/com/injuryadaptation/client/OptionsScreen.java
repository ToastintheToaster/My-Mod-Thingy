package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/** Everything about this mod that is up to each player. */
public class OptionsScreen extends Screen {
    private final Screen parent;

    public OptionsScreen(Screen parent) {
        super(Component.translatable("gui.injury_adaptation.options.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int y = height / 2 - 89;
        addRenderableWidget(Button.builder(placeText(), b -> {
            SoundConfig.MOODLES_LEFT.set(!SoundConfig.MOODLES_LEFT.get());
            b.setMessage(placeText());
        }).bounds(width / 2 - 120, y, 240, 20).build());
        toggle(y + 21, "moodles_move", SoundConfig.MOODLES_MOVE);
        toggle(y + 42, "ledges", SoundConfig.LEDGES);
        toggle(y + 63, "injuries", SoundConfig.SHOW_INJURIES);
        toggle(y + 84, "flash", SoundConfig.WHITE_FLASH);
        toggle(y + 105, "flatline", SoundConfig.FLATLINE_TONE);
        toggle(y + 126, "mute_music", SoundConfig.MUTE_MUSIC);
        toggle(y + 147, "still_bodies", SoundConfig.STILL_BODIES);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 60, y + 171, 120, 20).build());
    }

    private static Component placeText() {
        return Component.translatable("gui.injury_adaptation.options.moodles." + (SoundConfig.MOODLES_LEFT.get() ? "left" : "bottom"));
    }

    private void toggle(int y, String name, ForgeConfigSpec.BooleanValue value) {
        String key = "gui.injury_adaptation.options." + name;
        addRenderableWidget(Button.builder(CommonComponents.optionStatus(Component.translatable(key), value.get()), b -> {
            value.set(!value.get());
            b.setMessage(CommonComponents.optionStatus(Component.translatable(key), value.get()));
        }).bounds(width / 2 - 120, y, 240, 20).tooltip(Tooltip.create(Component.translatable(key + ".text"))).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 105, 0xFFFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        SoundConfig.SPEC.save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
