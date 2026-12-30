package com.injuryadaptation.client;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.wounds.Amputation;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.math.Axis;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.limbs.Limb;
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

/** Saw through a limb by moving the sword from side to side while it rests in the cut. No clicking needed. */
public class AmputationScreen extends Screen {
    private static final int RADIUS = 52;
    private static final int BONE = 15;
    private static final int PIXEL = 2;
    private static final float SWORD_SCALE = 7.0F;
    /** Sideways movement, in menu pixels, to cut through soft tissue with a perfectly average blade. */
    private static final float TRAVEL = 2300.0F;
    private static final float BONE_TOUGHNESS = 2.0F;
    private static final float FASTEST = 55.0F;
    private static final int REPORT_EVERY = 4;
    private static final int SMALLEST_REACH = 70;

    private final HealthScreen parent;
    private final Player target;
    private final Limb limb;
    private final InteractionHand hand;
    private final RandomSource random = RandomSource.create();

    private double mouseX;
    private double mouseY;
    private double swordX;
    private double swordY;
    private double lastSwordX;
    private double lastSwordY;
    private float progress;
    private int ticks;
    private int finishedFor = -1;
    private float soundTravel;

    public AmputationScreen(HealthScreen parent, Player target, Limb limb, InteractionHand hand) {
        super(Component.translatable("gui.injury_adaptation.amputate.title"));
        this.parent = parent;
        this.target = target;
        this.limb = limb;
        this.hand = hand;
    }

    @Override
    protected void init() {
        parent.BGmode = true;
        swordX = lastSwordX = mouseX = width / 2.0 + 90;
        swordY = lastSwordY = mouseY = centreY() - RADIUS - 40;
    }

    private int centreY() {
        return height / 2 + 10;
    }

    /** Height of the bottom of the cut. */
    private double cutY() {
        return centreY() - RADIUS + progress * RADIUS * 2;
    }

    private boolean inBone() {
        return Math.abs(cutY() - centreY()) < BONE;
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        mouseMoved(x, y);
        return true;
    }

    @Override
    public void tick() {
        parent.tick();
        ticks++;
        Player player = minecraft.player;
        if (player == null || !target.isAlive()) {
            onClose();
            return;
        }
        if (finishedFor >= 0) {
            if (++finishedFor > 25) onClose();
            return;
        }
        ItemStack blade = player.getItemInHand(hand);
        if (!Amputation.isBlade(blade) || PainBridge.isUnconscious(player) || target.distanceToSqr(player) > 16) {
            onClose();
            return;
        }

        lastSwordX = swordX;
        lastSwordY = swordY;
        // Pain makes the hand shake and drag behind the mouse.
        double pain = Wounds.health(player).map(h -> h.getTotalPain()).orElse(0.0) / 100;
        double shake = Math.min(1.2, pain) * 7;
        double follow = Mth.clamp(0.7 - pain * 0.35, 0.3, 0.7);
        double goalX = mouseX + (random.nextDouble() - 0.5) * shake;
        double goalY = mouseY + (random.nextDouble() - 0.5) * shake;
        swordX += (goalX - swordX) * follow;
        swordY += (goalY - swordY) * follow;

        // Above the limb the sword moves freely; over the limb it rests on the bottom of the cut.
        boolean over = Math.abs(swordX - width / 2.0) < RADIUS + SMALLEST_REACH;
        boolean touching = over && swordY >= cutY() - 4;
        if (touching) {
            swordY = cutY();
            float travel = Math.min(FASTEST, (float) Math.abs(swordX - lastSwordX));
            if (travel > 1) saw(travel, Amputation.sharpness(blade));
        }
        if (ticks % REPORT_EVERY == 0 && progress > 0 || progress >= 1) {
            Network.sendCut(target, limb, hand, progress);
        }
        // The server decides when the limb is really off.
        if (progress >= 1 && Prosthetics.isMissing(target, limb)) finishedFor = 0;
    }

    private void saw(float travel, float sharpness) {
        progress = Math.min(1, progress + travel * sharpness / TRAVEL / (inBone() ? BONE_TOUGHNESS : 1));
        soundTravel += travel;
        if (soundTravel > 70) {
            soundTravel = 0;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                    inBone() ? SoundEvents.GRINDSTONE_USE : SoundEvents.HONEY_BLOCK_SLIDE,
                    inBone() ? 1.5F + random.nextFloat() * 0.3F : 0.6F + random.nextFloat() * 0.2F, 0.5F));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        parent.render(graphics, -1, -1, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        graphics.fill(0, 0, width, height, 0xB0000000);
        boolean off = finishedFor >= 0;
        drawLimb(graphics, off);
        if (!off) drawSword(graphics, partialTick);

        int middle = width / 2;
        graphics.drawCenteredString(font, Component.translatable(off ? "gui.injury_adaptation.amputate.done"
                : "gui.injury_adaptation.amputate.saw"), middle, 18, off ? 0xFFFF6060 : 0xFFFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.amputate.bleeding"), middle, 30, 0xFFB0B0B0);
        int barY = height - 34;
        graphics.fill(middle - 61, barY - 1, middle + 61, barY + 6, 0xFFFFFFFF);
        graphics.fill(middle - 60, barY, middle + 60, barY + 5, 0xFF200808);
        graphics.fill(middle - 60, barY, middle - 60 + (int) (120 * progress), barY + 5, 0xFFC01818);
        graphics.drawCenteredString(font, Component.translatable("prototype_pain.gui.minigame_exit"), middle, height - 22, 0xFFFFFFFF);
        graphics.pose().popPose();
    }

    /** The limb seen end-on: skin around flesh around bone, opened from the top down. */
    private void drawLimb(GuiGraphics graphics, boolean off) {
        int cx = width / 2;
        int cy = centreY();
        double cut = cutY();
        for (int y = -RADIUS; y < RADIUS; y += PIXEL) {
            for (int x = -RADIUS; x < RADIUS; x += PIXEL) {
                double distance = Math.sqrt((x + 1) * (x + 1) + (y + 1) * (y + 1));
                if (distance > RADIUS) continue;
                // Fixed per-pixel variation gives it a rough, hand-drawn look.
                int grain = (Mth.murmurHash3Mixer(x * 73 + y * 9176) & 15) - 8;
                boolean open = cy + y < cut;
                int color;
                if (distance > RADIUS - 6) color = open ? shade(0x7A2E28, grain) : shade(0xD9A07E, grain);
                else if (distance > RADIUS - 11) color = open ? shade(0x8E1E1E, grain) : shade(0xE3B65C, grain);
                else if (distance < BONE - 5) color = open ? shade(0x9C5148, grain) : shade(0xB9544A, grain);
                else if (distance < BONE) color = open ? shade(0xC9A9A0, grain) : shade(0xEDE6D2, grain);
                else color = open ? shade(0x5C0D0F, grain) : shade(0xA52A2C, grain);
                if (off) color = shade(color, -30);
                graphics.fill(cx + x, cy + y, cx + x + PIXEL, cy + y + PIXEL, 0xFF000000 | color);
            }
        }
        if (progress > 0 && !off) {
            int half = (int) Math.sqrt(Math.max(0, RADIUS * RADIUS - (cut - cy) * (cut - cy)));
            graphics.fill(cx - half, (int) cut - 1, cx + half, (int) cut + 2, 0xFF2A0406);
        }
        // Blood runs down as the cut gets deeper.
        for (int i = 0; i < progress * 14; i++) {
            int x = cx - RADIUS + 6 + (Mth.murmurHash3Mixer(i + 3) & 0x7FFFFFFF) % (RADIUS * 2 - 12);
            int fall = (ticks * 2 + i * 37) % 60;
            int startY = cy + (int) Math.sqrt(Math.max(0, RADIUS * RADIUS - (x - cx) * (x - cx)));
            graphics.fill(x, startY + fall, x + PIXEL, startY + fall + 5, (200 - fall * 3) << 24 | 0xA00F12);
        }
    }

    private static int shade(int rgb, int by) {
        int r = Mth.clamp((rgb >> 16 & 255) + by, 0, 255);
        int g = Mth.clamp((rgb >> 8 & 255) + by, 0, 255);
        int b = Mth.clamp((rgb & 255) + by, 0, 255);
        return r << 16 | g << 8 | b;
    }

    private void drawSword(GuiGraphics graphics, float partialTick) {
        ItemStack blade = minecraft.player.getItemInHand(hand);
        double x = Mth.lerp(partialTick, lastSwordX, swordX);
        double y = Mth.lerp(partialTick, lastSwordY, swordY);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(SWORD_SCALE, SWORD_SCALE, 1);
        // Item pictures point to the top right; turned so the blade lies flat, pointing left.
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(-135));
        graphics.renderItem(blade, -8, -8);
        graphics.pose().popPose();
    }

    @Override
    public void onClose() {
        parent.BGmode = false;
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void removed() {
        parent.BGmode = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
