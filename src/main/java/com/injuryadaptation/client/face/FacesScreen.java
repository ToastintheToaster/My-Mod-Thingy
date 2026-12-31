package com.injuryadaptation.client.face;

import com.injuryadaptation.mind.Fear;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Paint your own fear faces, or drop a picture on the window. */
public class FacesScreen extends Screen {
    private static final Fear.Stage[] STAGES = {Fear.Stage.PARANOID, Fear.Stage.SCARED, Fear.Stage.PANICKED, Fear.Stage.TERRIFIED};
    private static final int CANVAS = 128;
    private static final int SWATCH = 13;
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFC8C8C8, 0xFF808080, 0xFF404040, 0xFF000000, 0xFF20181C,
            0xFFFFE0C4, 0xFFE8B48C, 0xFFB97D56, 0xFF7A4A30, 0xFF4A2A1C, 0xFF2A0C10,
            0xFFFF5050, 0xFFC01818, 0xFF7A0C0C, 0xFF3A1418, 0xFFFF9A3C, 0xFFFFE04A,
            0xFF70C8F0, 0xFF2C6FD0, 0xFF1C2A60, 0xFF6ED06E, 0xFF2A7A34, 0xFFB070E0};

    private final Screen parent;
    private Fear.Stage stage = Fear.Stage.SCARED;
    private FearFaces.Face face;
    private int color = PALETTE[0];
    private boolean changed;
    private Component message = Component.empty();
    private int messageTicks;

    public FacesScreen(Screen parent) {
        super(Component.translatable("gui.injury_adaptation.faces.title"));
        this.parent = parent;
    }

    private int left() {
        return width / 2 - 158;
    }

    private int top() {
        return Math.max(44, height / 2 - 72);
    }

    private int side() {
        return left() + CANVAS + 12;
    }

    @Override
    protected void init() {
        if (face == null) open(stage);
        for (int i = 0; i < STAGES.length; i++) {
            Fear.Stage each = STAGES[i];
            Button tab = addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.fear." + each.name().toLowerCase(java.util.Locale.ROOT)), b -> {
                save();
                open(each);
                rebuildWidgets();
            }).bounds(left() + i * 80, top() - 22, 77, 18).build());
            tab.active = each != stage;
        }
        int y = top() + 62;
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.faces.erase"), b -> color = 0).bounds(side(), y, 88, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.faces.finer", face.size), b -> resizeFace()).bounds(side() + 91, y, 88, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.faces.clear"), b -> {
            java.util.Arrays.fill(face.pixels, 0);
            touched();
        }).bounds(side(), y + 21, 88, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.faces.reset"), b -> {
            changed = false;
            FearFaces.reset(stage);
            open(stage);
            rebuildWidgets();
        }).bounds(side() + 91, y + 21, 88, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.injury_adaptation.faces.picture"), b -> choose()).bounds(side(), y + 42, 88, 18).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(side() + 91, y + 42, 88, 18).build());
    }

    private void open(Fear.Stage next) {
        stage = next;
        changed = false;
        FearFaces.Face custom = FearFaces.custom(next);
        face = custom != null ? custom.copy() : new FearFaces.Face(8, FearFaces.standard(next, 0));
    }

    /** Doubles the number of pixels, or goes back to eight. */
    private void resizeFace() {
        int size = face.size >= 32 ? 8 : face.size * 2;
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) pixels[i] = face.pixels[i / size * face.size / size * face.size + i % size * face.size / size];
        face.release();
        face = new FearFaces.Face(size, pixels);
        changed = true;
        rebuildWidgets();
    }

    private void touched() {
        changed = true;
        face.upload();
    }

    private void save() {
        if (changed) FearFaces.set(stage, face.copy());
        changed = false;
        face.release();
    }

    private void choose() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.png")).flip();
            String chosen = TinyFileDialogs.tinyfd_openFileDialog(Component.translatable("gui.injury_adaptation.faces.choose").getString(), null, filters, "PNG", false);
            if (chosen != null) use(Path.of(chosen));
        }
    }

    private void use(Path path) {
        FearFaces.Face read = path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png") ? FearFaces.read(path) : null;
        messageTicks = 80;
        message = Component.translatable(read == null ? "gui.injury_adaptation.faces.unsupported" : "gui.injury_adaptation.faces.added");
        if (read == null) return;
        face.release();
        face = read;
        changed = true;
        rebuildWidgets();
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!files.isEmpty()) use(files.get(0));
    }

    private boolean paint(double x, double y, int button) {
        int cell = CANVAS / face.size;
        int px = Mth.floor((x - left()) / cell);
        int py = Mth.floor((y - top()) / cell);
        if (px < 0 || py < 0 || px >= face.size || py >= face.size) return false;
        int at = py * face.size + px;
        if (button == 2) {
            if (face.pixels[at] != 0) color = face.pixels[at];
            return true;
        }
        int now = button == 1 ? 0 : color;
        if (face.pixels[at] != now) {
            face.pixels[at] = now;
            touched();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        int column = Mth.floor((x - side()) / (SWATCH + 1));
        int row = Mth.floor((y - top()) / (SWATCH + 1));
        if (column >= 0 && column < 12 && row >= 0 && row < 2) {
            color = PALETTE[row * 12 + column];
            return true;
        }
        return paint(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(x, y, button, dx, dy) || paint(x, y, button);
    }

    @Override
    public void tick() {
        if (messageTicks > 0) messageTicks--;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, top() - 42, 0xFFFFFFFF);
        ResourceLocation skin = minecraft.player == null ? null : minecraft.player.getSkinTextureLocation();
        int x = left();
        int y = top();
        graphics.fill(x - 1, y - 1, x + CANVAS + 1, y + CANVAS + 1, 0xFF000000);
        if (skin != null) PlayerFaceRenderer.draw(graphics, skin, x, y, CANVAS);
        int cell = CANVAS / face.size;
        for (int i = 0; i < face.pixels.length; i++) {
            int px = x + i % face.size * cell;
            int py = y + i / face.size * cell;
            if (face.pixels[i] != 0) graphics.fill(px, py, px + cell, py + cell, face.pixels[i]);
            boolean over = mouseX >= px && mouseX < px + cell && mouseY >= py && mouseY < py + cell;
            if (over) graphics.renderOutline(px, py, cell, cell, 0xFFFFFF60);
            else if (cell >= 8) graphics.renderOutline(px, py, cell + 1, cell + 1, 0x18000000);
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int px = side() + i % 12 * (SWATCH + 1);
            int py = y + i / 12 * (SWATCH + 1);
            graphics.fill(px, py, px + SWATCH, py + SWATCH, PALETTE[i]);
            if (color == PALETTE[i]) graphics.renderOutline(px - 1, py - 1, SWATCH + 2, SWATCH + 2, 0xFFFFFF60);
        }
        // How it will look on screen.
        graphics.drawString(font, Component.translatable("gui.injury_adaptation.faces.preview"), side(), y + 38, 0xFFA0A0A0);
        if (skin != null) FearFacePainter.draw(graphics, skin, stage, face, side() + 60, y + 32, 2.4F);
        graphics.drawCenteredString(font, messageTicks > 0 ? message : Component.translatable("gui.injury_adaptation.faces.help"),
                width / 2, y + CANVAS + 8, messageTicks > 0 ? 0xFFFFE070 : 0xFFA0A0A0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
