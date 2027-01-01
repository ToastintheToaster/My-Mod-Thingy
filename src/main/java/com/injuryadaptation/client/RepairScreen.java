package com.injuryadaptation.client;

import com.injuryadaptation.Network;
import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.ArrayList;
import java.util.List;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Drag the squares over the cracks. Black and white, and nothing can go wrong. */
public class RepairScreen extends Screen {
    private static final int WIDTH = 190;
    private static final int PLATE = 92;
    private static final int PATCH = 36;
    private static final int CRACKS = 3;
    private static final int SNAPS = 20;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    /** Pixels of one crack, around its middle. */
    private record Crack(int x, int y, List<int[]> pixels) {}

    private static final class Patch {
        double x;
        double y;
        int covers = -1;
    }

    private final Player target;
    @Nullable private final Limb limb;
    private final InteractionHand hand;
    private final List<Crack> cracks = new ArrayList<>();
    private final List<Patch> patches = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    @Nullable private Patch dragged;
    private double holdX;
    private double holdY;
    /** Ticks until the next set of cracks, or until it closes. */
    private int done = -1;
    private float before;

    private RepairScreen(Player target, @Nullable Limb limb, InteractionHand hand) {
        super(Component.translatable("gui.injury_adaptation.repair"));
        this.target = target;
        this.limb = limb;
        this.hand = hand;
    }

    public static void open(Player target, @Nullable Limb limb, InteractionHand hand) {
        Minecraft.getInstance().setScreen(new RepairScreen(target, limb, hand));
    }

    private ItemStack prosthetic() {
        return limb == null ? target.getItemInHand(hand) : Prosthetics.covering(target, limb);
    }

    private boolean canGoOn() {
        ItemStack stack = prosthetic();
        return stack.getItem() instanceof ProstheticItem && ProstheticItem.condition(stack) < ProstheticItem.WHOLE && minecraft != null
                && !Prosthetics.findMaterial(minecraft.player, stack).isEmpty();
    }

    @Override
    protected void init() {
        layOut();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - PLATE - PATCH - 34) / 2;
    }

    private void layOut() {
        cracks.clear();
        patches.clear();
        dragged = null;
        done = -1;
        before = ProstheticItem.condition(prosthetic());
        int part = WIDTH / CRACKS;
        for (int i = 0; i < CRACKS; i++) {
            cracks.add(crack(left() + part * i + part / 2 + random.nextInt(13) - 6, top() + 24 + random.nextInt(PLATE - 48)));
            Patch patch = new Patch();
            patch.x = left() + part * i + part / 2.0;
            patch.y = top() + PLATE + 20 + PATCH / 2.0;
            patches.add(patch);
        }
    }

    /** A few jagged arms from the middle, short enough to fit under one patch. */
    private Crack crack(int x, int y) {
        List<int[]> pixels = new ArrayList<>();
        int arms = 3 + random.nextInt(2);
        double turn = random.nextDouble() * Math.PI;
        for (int arm = 0; arm < arms; arm++) {
            double way = turn + arm * 2 * Math.PI / arms;
            double px = 0;
            double py = 0;
            for (int i = 0; i < 15; i++) {
                if (i % 3 == 0) way += (random.nextDouble() - 0.5) * 1.3;
                px += Math.cos(way);
                py += Math.sin(way);
                int ix = (int) Math.round(Math.max(-15, Math.min(15, px)));
                int iy = (int) Math.round(Math.max(-15, Math.min(15, py)));
                pixels.add(new int[] {ix, iy, i < 7 ? 2 : 1});
            }
        }
        return new Crack(x, y, pixels);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        graphics.fill(0, 0, width, height, 0xC0000000);
        int x = left();
        int y = top();
        ItemStack stack = prosthetic();
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.repair.title", stack.getHoverName().getString(),
                Math.round(ProstheticItem.condition(stack))), width / 2, y - 14, WHITE);
        graphics.fill(x, y, x + WIDTH, y + PLATE, WHITE);
        graphics.renderOutline(x + 2, y + 2, WIDTH - 4, PLATE - 4, BLACK);
        for (int[] rivet : new int[][] {{6, 6}, {WIDTH - 9, 6}, {6, PLATE - 9}, {WIDTH - 9, PLATE - 9}}) graphics.fill(x + rivet[0], y + rivet[1], x + rivet[0] + 3, y + rivet[1] + 3, BLACK);
        for (Crack crack : cracks) for (int[] p : crack.pixels) graphics.fill(crack.x + p[0], crack.y + p[1], crack.x + p[0] + p[2], crack.y + p[1] + p[2], BLACK);
        for (Patch patch : patches) if (patch != dragged) draw(graphics, patch);
        if (dragged != null) draw(graphics, dragged);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.repair.hint"), width / 2, y + PLATE + PATCH + 26, WHITE);
    }

    private static void draw(GuiGraphics graphics, Patch patch) {
        int x = (int) Math.round(patch.x) - PATCH / 2;
        int y = (int) Math.round(patch.y) - PATCH / 2;
        graphics.fill(x, y, x + PATCH, y + PATCH, BLACK);
        graphics.fill(x + 1, y + 1, x + PATCH - 1, y + PATCH - 1, WHITE);
        graphics.renderOutline(x + 3, y + 3, PATCH - 6, PATCH - 6, BLACK);
        for (int i = 0; i < 4; i++) {
            int rx = x + (i % 2 == 0 ? 6 : PATCH - 9);
            int ry = y + (i < 2 ? 6 : PATCH - 9);
            graphics.fill(rx, ry, rx + 3, ry + 3, BLACK);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || done >= 0) return super.mouseClicked(x, y, button);
        for (int i = patches.size() - 1; i >= 0; i--) {
            Patch patch = patches.get(i);
            if (patch.covers >= 0 || Math.abs(x - patch.x) > PATCH / 2.0 || Math.abs(y - patch.y) > PATCH / 2.0) continue;
            dragged = patch;
            holdX = patch.x - x;
            holdY = patch.y - y;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragged == null) return super.mouseDragged(x, y, button, dx, dy);
        dragged.x = x + holdX;
        dragged.y = y + holdY;
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        Patch patch = dragged;
        dragged = null;
        if (patch == null) return super.mouseReleased(x, y, button);
        for (int i = 0; i < cracks.size(); i++) {
            int at = i;
            Crack crack = cracks.get(i);
            if (patches.stream().anyMatch(other -> other.covers == at) || Math.abs(crack.x - patch.x) > SNAPS || Math.abs(crack.y - patch.y) > SNAPS) continue;
            patch.x = crack.x;
            patch.y = crack.y;
            patch.covers = i;
            play(1.2F + i * 0.1F);
            break;
        }
        if (patches.stream().allMatch(any -> any.covers >= 0)) {
            Network.sendRepair(target, limb, hand);
            done = 0;
        }
        return true;
    }

    private static void play(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ADD_ITEM, pitch, 0.9F));
    }

    @Override
    public void tick() {
        if (!(prosthetic().getItem() instanceof ProstheticItem) || minecraft == null || minecraft.player == null || !minecraft.player.isAlive()) {
            onClose();
            return;
        }
        if (done < 0) return;
        done++;
        // The server answers with the new condition.
        boolean answered = ProstheticItem.condition(prosthetic()) > before + 0.5F;
        if (done < 12 || !answered && done < 50) return;
        if (canGoOn()) layOut();
        else onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
