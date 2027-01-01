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
import net.minecraft.Util;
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

/** Drag each pad onto its side of the chest, wait while the rhythm is analyzed, then press the button if a shock is advised. All in black and white. */
public class DefibrillatorScreen extends Screen {
    private static final int LINE = 0xFFE8E8E8;
    private static final int DIM = 0xFF707070;
    private static final int BLACK = 0xFF000000;
    private static final int PANEL_WIDTH = 204;
    private static final int PANEL_HEIGHT = 36;
    private static final int BUTTON_WIDTH = 58;
    private static final int ANALYSIS_TICKS = 60;

    /** The first belongs on the left of the screen, the second on the right. Where its middle is, once it sticks. */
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
    /** Which edge of the screen each pad waits at is up to chance. */
    private final boolean swapped = random.nextBoolean();
    private int held = -1;
    private double grabX;
    private double grabY;
    private double mouseX;
    private double mouseY;
    private int analysis;
    /** Null until the rhythm has been analyzed. */
    private Boolean advised;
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
        if (mc.screen == null && BodyCheck.lookedAt() != null || mc.screen instanceof BodyScreen) {
            mc.player.displayClientMessage(Component.translatable("message.injury_adaptation.body.too_late"), true);
            return;
        }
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
            screen.startOver();
        }
    }

    /** Connected to a heart that has stopped. */
    boolean isFlat() {
        return pads[0].placed && pads[1].placed && pulse.isStopped();
    }

    private void startOver() {
        analysis = 0;
        advised = null;
    }

    @Override
    protected void init() {
        parent.BGmode = true;
    }

    int chestHalf() {
        return Mth.clamp((int) (width * 0.27), 70, 180);
    }

    int chestTop() {
        return 34;
    }

    int chestBottom() {
        return height - PANEL_HEIGHT - 14;
    }

    int padWidth() {
        return Mth.clamp(Math.min(height / 4, chestHalf() - 14), 40, 84) / 2 * 2;
    }

    int padHeight() {
        return padWidth() * 5 / 4 / 2 * 2;
    }

    double padX(int index) {
        if (held == index) return mouseX - grabX;
        if (pads[index].placed) return width / 2.0 + pads[index].x;
        double aside = (width / 2.0 + chestHalf()) / 2;
        return width / 2.0 + (index == 0 != swapped ? -aside : aside);
    }

    double padY(int index) {
        if (held == index) return mouseY - grabY;
        return pads[index].placed ? pads[index].y : height / 2.0 + 20;
    }

    private int panelLeft() {
        return width / 2 - PANEL_WIDTH / 2;
    }

    private int panelTop() {
        return height - PANEL_HEIGHT - 6;
    }

    int buttonX() {
        return panelLeft() + PANEL_WIDTH - BUTTON_WIDTH / 2 - 5;
    }

    int buttonY() {
        return panelTop() + 13;
    }

    private boolean isOverButton(double x, double y) {
        return Math.abs(x - buttonX()) <= BUTTON_WIDTH / 2.0 && Math.abs(y - buttonY()) <= 10;
    }

    private PlayerHealthData health() {
        return Wounds.health(target).orElse(null);
    }

    private ItemStack device() {
        return minecraft.player.getItemInHand(hand);
    }

    private boolean arePadsOn() {
        return pads[0].placed && pads[1].placed && held < 0;
    }

    private boolean isReady() {
        return arePadsOn() && charging < 0 && Boolean.TRUE.equals(advised) && DefibrillatorItem.charges(device()) > 0;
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
        PlayerHealthData health = health();
        pulse.tick(target, health);
        sinceShock++;
        // The server would have fired by now.
        if (charging >= 0 && ++charging > Shocks.CHARGE_TICKS + 60) charging = -1;
        if (arePadsOn() && charging < 0 && sinceShock > 50) analyze(health != null && Heart.fibrillation(health) > 0);
    }

    private void analyze(boolean needed) {
        if (advised != null) {
            // Things can change afterwards.
            if (advised && !needed) advised = false;
            else if (!advised && needed) startOver();
            return;
        }
        analysis++;
        if (analysis % 12 == 1) play(SoundEvents.NOTE_BLOCK_BIT.value(), 0.8F, 0.25F);
        if (analysis < ANALYSIS_TICKS) return;
        advised = needed;
        play(SoundEvents.NOTE_BLOCK_BIT.value(), needed ? 1.7F : 0.55F, 0.6F);
    }

    private void play(net.minecraft.sounds.SoundEvent sound, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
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
        if (isOverButton(x, y)) {
            boolean ready = isReady();
            play(ready ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.DISPENSER_FAIL, 1.2F, 0.6F);
            if (ready) {
                charging = 0;
                Network.sendCharge(target, hand, true);
            }
            return true;
        }
        for (int i = 1; i >= 0; i--) {
            if (Math.abs(x - padX(i)) <= padWidth() / 2.0 && Math.abs(y - padY(i)) <= padHeight() / 2.0) {
                grabX = x - padX(i);
                grabY = y - padY(i);
                held = i;
                pads[i].placed = false;
                startOver();
                return true;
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
        double dx = padX(held) - width / 2.0;
        double at = padY(held);
        Pad pad = pads[held];
        boolean left = held == 0;
        held = -1;
        // Only sticks where its arrow points.
        if (dx < 0 != left || Math.abs(dx) > chestHalf() + 6 || at < chestTop() - 6 || at > chestBottom() + 6) {
            if (Math.abs(dx) <= chestHalf()) play(SoundEvents.DISPENSER_FAIL, 1.2F, 0.5F);
            return true;
        }
        double side = Mth.clamp(Math.abs(dx), padWidth() / 2.0 + 3, chestHalf() - padWidth() / 2.0 - 3);
        pad.x = left ? -side : side;
        pad.y = Mth.clamp(at, chestTop() + padHeight() / 2.0 + 4, chestBottom() - padHeight() / 2.0 - 4);
        pad.placed = true;
        play(SoundEvents.SLIME_BLOCK_PLACE, 1.5F, 0.5F);
        return true;
    }

    private Component instruction() {
        String key;
        if (sinceShock < 80 && result != null) key = result.name().toLowerCase(Locale.ROOT);
        else if (charging >= 0) key = "charging";
        else if (DefibrillatorItem.charges(device()) <= 0) key = "empty";
        else if (!arePadsOn()) key = "pads";
        else if (advised == null) key = "analyzing";
        else key = advised ? "ready" : "normal";
        return Component.translatable("gui.injury_adaptation.defibrillator." + key);
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        graphics.fill(0, 0, width, height, BLACK);
        // The body jumps at the shock.
        float jump = sinceShock < 8 ? (float) Math.sin((sinceShock + partialTick) / 8 * Math.PI) * 9 : 0;
        graphics.pose().pushPose();
        graphics.pose().translate(0, -jump, 0);
        drawBody(graphics, partialTick);
        graphics.pose().popPose();
        for (int i = 0; i < 2; i++) drawCable(graphics, i, pads[i].placed ? jump : 0);
        for (int i = 0; i < 2; i++) drawPad(graphics, i, pads[i].placed ? jump : 0);
        if (sinceShock < 10) drawSparks(graphics);
        drawPanel(graphics, partialTick);
        boolean faint = charging >= 0 && charging / 5 % 2 == 0;
        Component text = instruction();
        int half = font.width(text) / 2 + 4;
        graphics.fill(width / 2 - half, 4, width / 2 + half, 17, BLACK);
        graphics.drawCenteredString(font, text, width / 2, 7, faint ? 0xFF909090 : 0xFFFFFFFF);
        Component leave = Component.translatable("gui.injury_adaptation.defibrillator.leave");
        if (font.width(leave) + 12 < panelLeft()) graphics.drawString(font, leave, 6, height - 13, DIM);
        float flash = 1 - (sinceShock + partialTick) / 9;
        if (flash > 0) graphics.fill(0, 0, width, height, 600, (int) (flash * 230) << 24 | 0xFFFFFF);
    }

    private static void frame(GuiGraphics graphics, int left, int top, int right, int bottom, int fill, int edge) {
        graphics.fill(left + 2, top, right - 2, bottom, edge);
        graphics.fill(left, top + 2, right, bottom - 2, edge);
        graphics.fill(left + 2, top + 2, right - 2, bottom - 2, fill);
    }

    private void drawBody(GuiGraphics graphics, float partialTick) {
        int x = width / 2;
        int top = chestTop();
        int bottom = chestBottom();
        int half = chestHalf();
        int arm = (bottom - top) / 3;
        // Neck, arms and chest, in the style of the CPR minigame.
        frame(graphics, x - half / 3, -4, x + half / 3, top + 4, BLACK, LINE);
        frame(graphics, -4, top + 8, x - half + 4, top + 8 + arm, BLACK, LINE);
        frame(graphics, x + half - 4, top + 8, width + 4, top + 8 + arm, BLACK, LINE);
        frame(graphics, x - half, top, x + half, bottom, BLACK, LINE);
        for (int row = top + 6; row < bottom - 6; row += 10) graphics.fill(x - 1, row, x + 1, row + 5, 0xFF404040);
        int ribs = 5;
        for (int rib = 0; rib < ribs; rib++) {
            int from = top + 22 + rib * (bottom - top - 40) / ribs;
            for (int step = 0; step * 2 < half - 24; step++) {
                int down = from + (int) (step * step * 0.013);
                graphics.fill(x - 12 - step * 2, down, x - 10 - step * 2, down + 2, 0xFF262626);
                graphics.fill(x + 10 + step * 2, down, x + 12 + step * 2, down + 2, 0xFF262626);
            }
        }
        PlayerHealthData health = health();
        if (health != null) drawHeart(graphics, x + 14, (top + bottom) / 2 - 8, health);
        // Free sides light up, more while their pad is on its way.
        for (int i = 0; i < 2; i++) {
            if (pads[i].placed) continue;
            int glow = held == i ? 0x38 + (int) (0x18 * Math.sin(Util.getMillis() / 150.0)) : 0x12;
            int from = i == 0 ? x - half + 4 : x + 3;
            graphics.fill(from, top + 4, from + half - 7, bottom - 4, glow << 24 | 0xFFFFFF);
        }
        if (arePadsOn() && advised == null && charging < 0 && analysis > 0) {
            // A scanning line, down and up again.
            float way = Math.min(1, (analysis + partialTick) / ANALYSIS_TICKS) * 2;
            int row = (int) Mth.lerp(way > 1 ? 2 - way : way, top + 5, bottom - 7);
            graphics.fill(x - half + 4, row, x + half - 4, row + 2, 0xB0FFFFFF);
            graphics.fill(x - half + 4, row - 6, x + half - 4, row + 8, 0x18FFFFFF);
        }
    }

    /** Beats, trembles or lies still. */
    private void drawHeart(GuiGraphics graphics, int x, int y, PlayerHealthData health) {
        String[] shape = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
        float gone = Heart.fibrillation(health);
        int shake = pulse.isStopped() || gone <= 0 ? 0 : random.nextInt(2);
        int color = pulse.isStopped() ? 0xFF303030 : gone > 0 ? 0xFF707070 : 0xFFA0A0A0;
        int swell = !pulse.isStopped() && gone <= 0 && pulse.isAboutToBeat() ? 1 : 0;
        for (int row = 0; row < shape.length; row++) {
            for (int column = 0; column < 7; column++) {
                if (shape[row].charAt(column) != '#') continue;
                int left = x + (column - 3) * 5 + shake;
                int top = y + (row - 3) * 5 - swell;
                graphics.fill(left, top, left + 5, top + 5, color);
            }
        }
    }

    /** Heart rate and rhythm, and the button. */
    private void drawPanel(GuiGraphics graphics, float partialTick) {
        int left = panelLeft();
        int top = panelTop();
        frame(graphics, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, BLACK, LINE);
        PlayerHealthData health = health();
        int rate = health == null || pulse.isStopped() ? 0 : Math.round(pulse.rate() > 0 ? pulse.rate() : health.getBPM());
        graphics.pose().pushPose();
        graphics.pose().translate(left + 8, top + 7, 0);
        graphics.pose().scale(1.5F, 1.5F, 1);
        graphics.drawString(font, String.valueOf(rate), 0, 0, 0xFFFFFFFF, false);
        graphics.pose().popPose();
        graphics.drawString(font, "BPM", left + 8, top + 22, 0xFFA0A0A0, false);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, -480);
        line.draw(graphics, left + 86, top + 20, 2, 24, 7, 1, 0xFFFFFF, 1);
        graphics.pose().popPose();

        boolean ready = isReady();
        boolean pressed = charging >= 0;
        int buttonLeft = buttonX() - BUTTON_WIDTH / 2;
        int buttonTop = buttonY() - 10 + (pressed ? 1 : 0);
        boolean bright = ready && (isOverButton(mouseX, mouseY) || Util.getMillis() / 350 % 2 == 0);
        frame(graphics, buttonLeft, buttonTop, buttonLeft + BUTTON_WIDTH, buttonTop + 20, bright ? 0xFFFFFFFF : BLACK, ready || pressed ? LINE : 0xFF505050);
        if (pressed) {
            float full = Math.min(1, (charging + partialTick) / Shocks.CHARGE_TICKS);
            graphics.fill(buttonLeft + 2, buttonTop + 2, buttonLeft + 2 + (int) ((BUTTON_WIDTH - 4) * full), buttonTop + 18, 0xFF8A8A8A);
        }
        Component label = pressed ? Component.literal(String.valueOf(Mth.ceil((Shocks.CHARGE_TICKS - Math.min(Shocks.CHARGE_TICKS, charging)) / 20.0F)))
                : Component.translatable("gui.injury_adaptation.defibrillator.shock");
        graphics.drawString(font, label, buttonX() - font.width(label) / 2, buttonTop + 6, bright ? BLACK : ready || pressed ? 0xFFFFFFFF : 0xFF606060, false);
        // One mark for each shock left.
        int charges = DefibrillatorItem.charges(device());
        for (int i = 0; i < DefibrillatorItem.CHARGES; i++) {
            int mark = buttonX() - DefibrillatorItem.CHARGES * 3 + i * 6 + 1;
            graphics.fill(mark, top + 27, mark + 4, top + 31, i < charges ? 0xFFD0D0D0 : 0xFF303030);
        }
    }

    private void drawPad(GuiGraphics graphics, int index, float jump) {
        int x = (int) padX(index);
        int y = (int) (padY(index) - jump);
        int half = padWidth() / 2;
        int tall = padHeight() / 2;
        boolean live = charging >= 0 && charging / 3 % 2 == 0;
        frame(graphics, x - half - 2, y - tall - 2, x + half + 2, y + tall + 2, BLACK, BLACK);
        frame(graphics, x - half, y - tall, x + half, y + tall, live ? 0xFFFFFFFF : 0xFFCFCFCF, 0xFF8A8A8A);
        frame(graphics, x - half + 6, y - tall + 6, x + half - 6, y + tall - 6, live ? 0xFFE8E8E8 : 0xFFB4B4B4, 0xFF9A9A9A);
        // A thick arrow to the side it belongs on.
        int cell = Math.max(2, padWidth() / 18);
        int way = index == 0 ? -1 : 1;
        for (int column = -5; column <= 5; column++) {
            int reach = column >= 0 ? 5 - column : 2;
            if (reach == 0) reach = 1;
            int at = x + way * column * cell;
            graphics.fill(at - cell / 2, y - reach * cell, at - cell / 2 + cell, y + reach * cell, 0xFF101010);
        }
    }

    /** Hangs from the pad down to the panel. */
    private void drawCable(GuiGraphics graphics, int index, float jump) {
        double fromX = width / 2.0 + (index == 0 ? -30 : 30);
        double fromY = panelTop();
        double toX = padX(index);
        double toY = padY(index) - jump + padHeight() / 2.0 - 2;
        int steps = 110;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = (int) Mth.lerp(t * t * (3 - 2 * t), fromX, toX) / 2 * 2;
            int y = (int) (Mth.lerp(t, fromY, toY) + Math.sin(t * Math.PI) * 5) / 2 * 2;
            graphics.fill(x, y, x + 2, y + 2, 0xFF606060);
        }
    }

    private void drawSparks(GuiGraphics graphics) {
        if (!pads[0].placed || !pads[1].placed) return;
        for (int arc = 0; arc < 4; arc++) {
            double y = 0;
            for (int i = 0; i <= 70; i++) {
                double t = i / 70.0;
                y += (random.nextDouble() - 0.5) * 9;
                int x = (int) Mth.lerp(t, padX(0), padX(1));
                int top = (int) (Mth.lerp(t, padY(0), padY(1)) + y * Math.sin(t * Math.PI));
                graphics.fill(x, top, x + 3, top + 3, arc < 2 ? 0xFFFFFFFF : 0xFFB0B0B0);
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
