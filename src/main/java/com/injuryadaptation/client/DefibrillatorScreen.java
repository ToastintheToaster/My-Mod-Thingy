package com.injuryadaptation.client;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.heart.DefibrillatorItem;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.heart.Shocks;
import com.injuryadaptation.wounds.Wounds;
import java.util.Locale;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Drag a pad onto each side of the chest, press the button, wait for the charge. */
public class DefibrillatorScreen extends Screen {
    private static final int CHEST_WIDTH = 104;
    private static final int CHEST_HEIGHT = 112;
    private static final int DEVICE_WIDTH = 124;
    private static final int DEVICE_HEIGHT = 112;
    private static final int PAD_WIDTH = 26;
    private static final int PAD_HEIGHT = 32;
    private static final int LINE = 0xFFE8E8E8;
    private static final int RED = 0xFFFF4040;
    private static final int GREEN = 0x40FF70;

    /** Where its middle is, seen from the middle of the chest, once it sticks. */
    private static final class Pad {
        boolean placed;
        double x;
        double y;
    }

    private final HealthScreen parent;
    private final Player target;
    private final InteractionHand hand;
    private final RandomSource random = RandomSource.create();
    private final Pulse pulse = new Pulse();
    private final HeartLine line = new HeartLine(pulse);
    private final Pad[] pads = {new Pad(), new Pad()};
    private int held = -1;
    private double grabX;
    private double grabY;
    private double mouseX;
    private double mouseY;
    /** Ticks since the button was pressed, or -1. */
    private int charging = -1;
    private int sinceShock = 1000;
    private Shocks.Result result;

    public DefibrillatorScreen(HealthScreen parent, Player target, InteractionHand hand) {
        super(Component.translatable("item.injury_adaptation.defibrillator"));
        this.parent = parent;
        this.target = target;
        this.hand = hand;
    }

    /** From the health menu, or straight from the hand, in which case the menu opens behind it. */
    public static void open(Player target, InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || PainBridge.isUnconscious(mc.player)) return;
        if (!(mc.screen instanceof HealthScreen)) mc.setScreen(new HealthScreen(target.getUUID()));
        if (mc.screen instanceof HealthScreen menu) mc.setScreen(new DefibrillatorScreen(menu, target, hand));
    }

    /** The server says a defibrillator went off, used by or on this player. */
    public static void onShock(int userId, int targetId, Shocks.Result result) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.player.getId() == targetId) MindOverlay.flash();
        if (mc.player.getId() == userId && mc.screen instanceof DefibrillatorScreen screen && screen.target.getId() == targetId) {
            screen.charging = -1;
            screen.sinceShock = 0;
            screen.result = result;
        }
    }

    @Override
    protected void init() {
        parent.BGmode = true;
    }

    private int chestX() {
        return width / 2 - 72;
    }

    private int middleY() {
        return height / 2 + 6;
    }

    private int deviceX() {
        return width / 2 + 14;
    }

    private int deviceY() {
        return middleY() - DEVICE_HEIGHT / 2;
    }

    private double padX(int index) {
        if (held == index) return mouseX - grabX;
        return pads[index].placed ? chestX() + pads[index].x : deviceX() + 24 + index * 32;
    }

    private double padY(int index) {
        if (held == index) return mouseY - grabY;
        return pads[index].placed ? middleY() + pads[index].y : deviceY() + DEVICE_HEIGHT + 24;
    }

    private PlayerHealthData health() {
        return Wounds.health(target).orElse(null);
    }

    private ItemStack device() {
        return minecraft.player.getItemInHand(hand);
    }

    private boolean isReady() {
        PlayerHealthData health = health();
        return pads[0].placed && pads[1].placed && held < 0 && charging < 0 && sinceShock > 30
                && DefibrillatorItem.charges(device()) > 0 && health != null && Heart.fibrillation(health) > 0;
    }

    private boolean isOverButton(double x, double y) {
        int left = deviceX() + 62;
        int top = deviceY() + 60;
        return x >= left && x < left + 52 && y >= top && y < top + 40;
    }

    @Override
    public void tick() {
        parent.tick();
        Player player = minecraft.player;
        if (player == null || minecraft.screen != this) return;
        if (!target.isAlive() || PainBridge.isUnconscious(player) || !(device().getItem() instanceof DefibrillatorItem)
                || target.distanceToSqr(player) > 16) {
            onClose();
            return;
        }
        pulse.tick(target, health());
        sinceShock++;
        // The server would have fired by now.
        if (charging >= 0 && ++charging > Shocks.CHARGE_TICKS + 60) charging = -1;
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        mouseMoved(x, y);
        if (button != 0 || charging >= 0) return true;
        for (int i = 1; i >= 0; i--) {
            if (Math.abs(x - padX(i)) <= PAD_WIDTH / 2.0 && Math.abs(y - padY(i)) <= PAD_HEIGHT / 2.0) {
                grabX = x - padX(i);
                grabY = y - padY(i);
                held = i;
                pads[i].placed = false;
                return true;
            }
        }
        if (isOverButton(x, y)) {
            boolean ready = isReady();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ready ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.DISPENSER_FAIL, 1.2F));
            if (ready) {
                charging = 0;
                Network.sendCharge(target, hand, true);
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        mouseMoved(x, y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        mouseMoved(x, y);
        if (button != 0 || held < 0) return true;
        double dx = padX(held) - chestX();
        double dy = padY(held) - middleY();
        Pad pad = pads[held];
        Pad other = pads[1 - held];
        held = -1;
        boolean left = dx < 0;
        // Each side of the chest takes one pad.
        if (Math.abs(dx) > CHEST_WIDTH / 2.0 + 4 || Math.abs(dy) > CHEST_HEIGHT / 2.0 + 4 || other.placed && other.x < 0 == left) return true;
        double side = Mth.clamp(Math.abs(dx), PAD_WIDTH / 2.0 + 2, CHEST_WIDTH / 2.0 - PAD_WIDTH / 2.0 - 3);
        pad.x = left ? -side : side;
        pad.y = Mth.clamp(dy, -CHEST_HEIGHT / 2.0 + PAD_HEIGHT / 2.0 + 3, CHEST_HEIGHT / 2.0 - PAD_HEIGHT / 2.0 - 3);
        pad.placed = true;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SLIME_BLOCK_PLACE, 1.5F, 0.5F));
        return true;
    }

    private Component instruction() {
        PlayerHealthData health = health();
        String key;
        if (sinceShock < 80 && result != null) key = result.name().toLowerCase(Locale.ROOT);
        else if (charging >= 0) key = "charging";
        else if (DefibrillatorItem.charges(device()) <= 0) key = "empty";
        else if (health != null && Heart.fibrillation(health) <= 0) key = "normal";
        else if (!pads[0].placed || !pads[1].placed) key = "pads";
        else key = "ready";
        return Component.translatable("gui.injury_adaptation.defibrillator." + key);
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        parent.render(graphics, -1, -1, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(0, 0, width, height, 0xC0000000);
        // The body jumps at the shock.
        float jump = sinceShock < 8 ? (float) Math.sin((sinceShock + partialTick) / 8 * Math.PI) * 6 : 0;
        graphics.pose().pushPose();
        graphics.pose().translate(0, -jump, 0);
        drawBody(graphics);
        graphics.pose().popPose();
        drawDevice(graphics, partialTick);
        for (int i = 0; i < 2; i++) drawCable(graphics, i, pads[i].placed ? jump : 0);
        for (int i = 0; i < 2; i++) drawPad(graphics, i, pads[i].placed ? jump : 0);
        if (sinceShock < 10) drawSparks(graphics);
        boolean warning = charging >= 0 && charging / 5 % 2 == 0;
        graphics.drawCenteredString(font, instruction(), width / 2, middleY() - DEVICE_HEIGHT / 2 - 34, warning ? RED : 0xFFFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.defibrillator.leave"), width / 2, height - 16, 0xFF909090);
        float flash = 1 - (sinceShock + partialTick) / 9;
        if (flash > 0) graphics.fill(0, 0, width, height, 600, (int) (flash * 230) << 24 | 0xFFFFFF);
        graphics.pose().popPose();
    }

    private static void frame(GuiGraphics graphics, int left, int top, int right, int bottom, int fill, int edge) {
        graphics.fill(left + 2, top, right - 2, bottom, edge);
        graphics.fill(left, top + 2, right, bottom - 2, edge);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, fill);
    }

    private void drawBody(GuiGraphics graphics) {
        int x = chestX();
        int y = middleY();
        int left = x - CHEST_WIDTH / 2;
        int top = y - CHEST_HEIGHT / 2;
        // Neck, shoulders and chest, in the style of the CPR minigame.
        frame(graphics, x - 20, top - 20, x + 20, top + 4, 0xFF0A0A0A, LINE);
        frame(graphics, left - 34, top + 6, left + 4, top + 40, 0xFF0A0A0A, LINE);
        frame(graphics, left + CHEST_WIDTH - 4, top + 6, left + CHEST_WIDTH + 34, top + 40, 0xFF0A0A0A, LINE);
        frame(graphics, left, top, left + CHEST_WIDTH, top + CHEST_HEIGHT, 0xFF000000, LINE);
        for (int row = top + 6; row < top + CHEST_HEIGHT - 6; row += 8) graphics.fill(x - 1, row, x + 1, row + 4, 0xFF4A4A4A);
        // Ribs.
        for (int rib = 0; rib < 4; rib++) {
            for (int step = 0; step < 17; step++) {
                int down = top + 24 + rib * 18 + (int) (step * step * 0.03);
                graphics.fill(x - 8 - step * 2, down, x - 6 - step * 2, down + 2, 0xFF242424);
                graphics.fill(x + 6 + step * 2, down, x + 8 + step * 2, down + 2, 0xFF242424);
            }
        }
        PlayerHealthData health = health();
        if (health != null) drawHeart(graphics, x + 9, y - 6, health);
        // Free sides light up while a pad is on its way.
        for (int side = -1; side <= 1; side += 2) {
            boolean taken = false;
            for (int i = 0; i < 2; i++) taken |= pads[i].placed && pads[i].x < 0 == side < 0;
            if (taken || charging >= 0) continue;
            int glow = held >= 0 ? 0x50 + (int) (0x30 * Math.sin(net.minecraft.Util.getMillis() / 150.0)) : 0x28;
            int from = side < 0 ? left + 4 : x + 3;
            graphics.fill(from, top + 4, from + CHEST_WIDTH / 2 - 7, top + CHEST_HEIGHT - 4, glow << 24 | 0x40B0FF);
        }
    }

    /** Beats, trembles or lies still. */
    private void drawHeart(GuiGraphics graphics, int x, int y, PlayerHealthData health) {
        String[] shape = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
        float gone = Heart.fibrillation(health);
        int shake = pulse.isStopped() || gone <= 0 ? 0 : random.nextInt(2);
        int color = pulse.isStopped() ? 0xFF4A4A50 : gone > 0 ? 0xFF8A2030 : 0xFFB02030;
        int swell = !pulse.isStopped() && gone <= 0 && pulse.isAboutToBeat() ? 1 : 0;
        for (int row = 0; row < shape.length; row++) {
            for (int column = 0; column < 7; column++) {
                if (shape[row].charAt(column) != '#') continue;
                int left = x + (column - 3) * 3 + shake;
                int top = y + (row - 3) * 3 - swell;
                graphics.fill(left, top, left + 3, top + 3, color);
            }
        }
    }

    private void drawDevice(GuiGraphics graphics, float partialTick) {
        int x = deviceX();
        int y = deviceY();
        frame(graphics, x + 34, y - 10, x + DEVICE_WIDTH - 34, y + 6, 0xFF1A1A1A, LINE);
        frame(graphics, x, y, x + DEVICE_WIDTH, y + DEVICE_HEIGHT, 0xFFB8791E, LINE);
        graphics.fill(x + 2, y + DEVICE_HEIGHT - 6, x + DEVICE_WIDTH - 2, y + DEVICE_HEIGHT - 2, 0xFF7E4F10);
        // The screen, with the patient's own heart line.
        frame(graphics, x + 8, y + 8, x + DEVICE_WIDTH - 8, y + 52, 0xFF04140A, 0xFF2A2A2A);
        for (int column = x + 14; column < x + DEVICE_WIDTH - 10; column += 10) graphics.fill(column, y + 10, column + 1, y + 50, 0xFF0A2A16);
        for (int row = y + 15; row < y + 50; row += 10) graphics.fill(x + 10, row, x + DEVICE_WIDTH - 10, row + 1, 0xFF0A2A16);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, -480);
        line.draw(graphics, x + DEVICE_WIDTH / 2, y + 34, 2, 25, 9, 1, GREEN, 1);
        graphics.pose().popPose();
        PlayerHealthData health = health();
        int rate = health == null || pulse.isStopped() ? 0 : Math.round(health.getBPM());
        graphics.drawString(font, rate + " BPM", x + 12, y + 11, 0xFF000000 | GREEN, false);

        // Battery: one light for each shock left.
        int charges = DefibrillatorItem.charges(device());
        for (int i = 0; i < DefibrillatorItem.CHARGES; i++) {
            int left = x + 10 + i % 4 * 12;
            int top = y + 62 + i / 4 * 8;
            graphics.fill(left, top, left + 9, top + 5, i < charges ? 0xFF50E070 : 0xFF402A08);
        }
        // Charge.
        frame(graphics, x + 9, y + 82, x + 56, y + 98, 0xFF201404, 0xFF2A2A2A);
        float full = charging < 0 ? 0 : Math.min(1, (charging + partialTick) / Shocks.CHARGE_TICKS);
        if (full > 0) graphics.fill(x + 11, y + 84, x + 11 + (int) (43 * full), y + 96, full < 1 ? 0xFFFFC030 : 0xFFFF5030);
        if (charging >= 0) {
            String left = String.valueOf(Mth.ceil((Shocks.CHARGE_TICKS - Math.min(Shocks.CHARGE_TICKS, charging)) / 20.0F));
            graphics.drawCenteredString(font, left, x + 32, y + 86, 0xFFFFFFFF);
        }
        // The button.
        boolean ready = isReady();
        boolean pressed = charging >= 0;
        int left = x + 62;
        int top = y + 60 + (pressed ? 2 : 0);
        int color = pressed ? 0xFFFF7040 : ready ? isOverButton(mouseX, mouseY) ? 0xFFFF5050 : 0xFFD82828 : 0xFF5A2A20;
        frame(graphics, left, top, left + 52, top + 38, color, 0xFF2A1008);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.defibrillator.shock"), left + 26, top + 24, ready || pressed ? 0xFFFFFFFF : 0xFFA08070);
        int[][] bolt = {{3, 0, 3}, {2, 1, 3}, {1, 2, 5}, {3, 3, 2}, {2, 4, 2}, {2, 5, 1}};
        for (int[] row : bolt) graphics.fill(left + 19 + row[0] * 2, top + 7 + row[1] * 2, left + 19 + (row[0] + row[2]) * 2, top + 9 + row[1] * 2, ready || pressed ? 0xFFFFF070 : 0xFF907850);
    }

    private void drawPad(GuiGraphics graphics, int index, float jump) {
        int x = (int) padX(index);
        int y = (int) (padY(index) - jump);
        int left = x - PAD_WIDTH / 2;
        int top = y - PAD_HEIGHT / 2;
        boolean live = charging >= 0 && charging / 3 % 2 == 0;
        frame(graphics, left, top, left + PAD_WIDTH, top + PAD_HEIGHT, live ? 0xFFFFF2C0 : 0xFFDADADA, 0xFF6A6A6A);
        frame(graphics, left + 5, top + 5, left + PAD_WIDTH - 5, top + PAD_HEIGHT - 5, index == 0 ? 0xFFC03030 : 0xFF3060C0, 0xFF909090);
        graphics.fill(x - 4, y - 1, x + 4, y + 1, 0xFFFFFFFF);
        if (index == 0) graphics.fill(x - 1, y - 4, x + 1, y + 4, 0xFFFFFFFF);
    }

    /** Hangs through between the device and the pad. */
    private void drawCable(GuiGraphics graphics, int index, float jump) {
        double fromX = deviceX() + 24 + index * 32;
        double fromY = deviceY() + DEVICE_HEIGHT - 2;
        double toX = padX(index);
        double toY = padY(index) - jump + (pads[index].placed || held == index ? PAD_HEIGHT / 2.0 - 2 : -PAD_HEIGHT / 2.0 + 2);
        double sag = Math.min(40, Math.abs(toX - fromX) * 0.35);
        int steps = 70;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = (int) Mth.lerp(t, fromX, toX) / 2 * 2;
            int y = (int) (Mth.lerp(t, fromY, toY) + Math.sin(t * Math.PI) * sag) / 2 * 2;
            graphics.fill(x, y, x + 2, y + 2, index == 0 ? 0xFF8A2A2A : 0xFF2A4A8A);
        }
    }

    private void drawSparks(GuiGraphics graphics) {
        if (!pads[0].placed || !pads[1].placed) return;
        for (int arc = 0; arc < 3; arc++) {
            double y = 0;
            for (int i = 0; i <= 40; i++) {
                double t = i / 40.0;
                y += (random.nextDouble() - 0.5) * 7;
                double calm = Math.sin(t * Math.PI);
                int x = (int) Mth.lerp(t, padX(0), padX(1));
                int top = (int) (Mth.lerp(t, padY(0), padY(1)) + y * calm);
                graphics.fill(x, top, x + 2, top + 2, arc == 0 ? 0xFFFFFFFF : 0xFF80D0FF);
            }
        }
    }

    @Override
    public void onClose() {
        if (minecraft.screen == this) minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        parent.BGmode = false;
        if (charging >= 0) Network.sendCharge(target, hand, false);
        charging = -1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
