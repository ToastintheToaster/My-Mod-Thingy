package com.injuryadaptation.client.sound;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Choose your own MP3s: drop a file on a row, or press Add. */
public class SoundsScreen extends Screen {
    private static final int ROW = 20;
    private static final int TOP = 36;
    private static final int WIDTH = 330;

    private final Screen parent;
    private double mouseX;
    private double mouseY;
    private Component message = Component.empty();
    private int messageTicks;

    public SoundsScreen(Screen parent) {
        super(Component.translatable("gui.injury_adaptation.sounds.title"));
        this.parent = parent;
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    /** Rows get tighter on small windows instead of running off the bottom. */
    private int rowHeight() {
        return Math.min(ROW, (height - TOP - 28) / SoundTrigger.values().length);
    }

    @Override
    protected void init() {
        int buttonHeight = Math.min(16, rowHeight() - 1);
        for (SoundTrigger trigger : SoundTrigger.values()) {
            int y = TOP + trigger.ordinal() * rowHeight();
            int right = left() + WIDTH;
            boolean filled = !SoundFiles.list(trigger).isEmpty();
            addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.sounds.add"), b -> choose(trigger))
                    .bounds(right - 100, y, 34, buttonHeight).build());
            Button play = addRenderableWidget(Button.builder(Component.literal("\u25B6"), b -> {
                List<Path> files = SoundFiles.list(trigger);
                PlayerSounds.preview(PlayerSounds.isPreviewing(trigger) || files.isEmpty() ? null : files.get(0));
            }).bounds(right - 64, y, 20, buttonHeight).build());
            Button clear = addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.sounds.clear"), b -> {
                PlayerSounds.preview(null);
                SoundFiles.clear(trigger);
                rebuildWidgets();
            }).bounds(right - 42, y, 42, buttonHeight).build());
            play.active = clear.active = filled;
        }
        int y = height - 22;
        addRenderableWidget(new AbstractSliderButton(left(), y, 104, 20, volumeText(), SoundConfig.VOLUME.get()) {
            @Override
            protected void updateMessage() {
                setMessage(volumeText());
            }

            @Override
            protected void applyValue() {
                SoundConfig.VOLUME.set(value);
            }
        });
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.sounds.folder"),
                b -> Util.getPlatform().openFile(SoundFiles.root().toFile())).bounds(left() + 113, y, 104, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(left() + 226, y, 104, 20).build());
    }

    private static Component volumeText() {
        return Component.translatable("gui.injury_adaptation.sounds.volume", Math.round(SoundConfig.VOLUME.get() * 100));
    }

    private void choose(SoundTrigger trigger) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(2);
            filters.put(stack.UTF8("*.mp3")).put(stack.UTF8("*.ogg")).flip();
            String chosen = TinyFileDialogs.tinyfd_openFileDialog(Component.translatable("gui.injury_adaptation.sounds.choose").getString(),
                    null, filters, "MP3, OGG", false);
            if (chosen != null) add(trigger, List.of(Path.of(chosen)));
        }
    }

    private void add(SoundTrigger trigger, List<Path> files) {
        int added = 0;
        for (Path file : files) {
            if (SoundFiles.add(trigger, file)) added++;
        }
        message = added > 0 ? Component.translatable("gui.injury_adaptation.sounds.added", name(trigger))
                : Component.translatable("gui.injury_adaptation.sounds.unsupported");
        messageTicks = 80;
        rebuildWidgets();
    }

    private static Component name(SoundTrigger trigger) {
        return Component.translatable("gui.injury_adaptation.sounds.on." + trigger.id());
    }

    private int rowAt(double x, double y) {
        int row = (int) Math.floor((y - TOP) / rowHeight());
        return row >= 0 && row < SoundTrigger.values().length && x >= left() - 4 && x <= left() + WIDTH + 4 ? row : -1;
    }

    /** The mouse may not move during a drop, so ask where it is. */
    @Override
    public void onFilesDrop(List<Path> files) {
        double x = minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth();
        double y = minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight();
        int row = rowAt(x, y);
        if (row < 0) row = rowAt(mouseX, mouseY);
        if (row < 0) {
            message = Component.translatable("gui.injury_adaptation.sounds.miss");
            messageTicks = 80;
        } else {
            add(SoundTrigger.values()[row], files);
        }
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    @Override
    public void tick() {
        PlayerSounds.tickPreview();
        if (messageTicks > 0) messageTicks--;
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 8, 0xFFFFFFFF);
        graphics.drawCenteredString(font, messageTicks > 0 ? message : Component.translatable("gui.injury_adaptation.sounds.help"),
                width / 2, 20, messageTicks > 0 ? 0xFFFFE070 : 0xFFA0A0A0);
        int hovered = rowAt(mx, my);
        for (SoundTrigger trigger : SoundTrigger.values()) {
            int y = TOP + trigger.ordinal() * rowHeight();
            if (hovered == trigger.ordinal()) graphics.fill(left() - 4, y - 1, left() + WIDTH + 4, y + rowHeight() - 2, 0x30FFFFFF);
            graphics.drawString(font, name(trigger), left(), y + 4, 0xFFFFFFFF);
            List<Path> files = SoundFiles.cached(trigger);
            String text = files.isEmpty() ? trigger == SoundTrigger.BRAIN_FLASH ? Component.translatable("gui.injury_adaptation.sounds.cave").getString() : "-" : files.size() == 1 ? files.get(0).getFileName().toString()
                    : Component.translatable("gui.injury_adaptation.sounds.several", files.size()).getString();
            graphics.drawString(font, font.plainSubstrByWidth(text, 128), left() + 96, y + 4, files.isEmpty() ? 0xFF707070 : 0xFF90D890);
        }
        super.render(graphics, mx, my, partialTick);
    }

    @Override
    public void onClose() {
        PlayerSounds.preview(null);
        SoundConfig.SPEC.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
