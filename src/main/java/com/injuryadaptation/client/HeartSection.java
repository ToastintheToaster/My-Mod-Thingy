package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.mixin.pain.HealthScreenAccessor;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Heart rate and rhythm in the health menu, in a part of their own between the brain and the chosen limb. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class HeartSection {
    /** What is below the line in Prototype: Pain's box moves down by this much. */
    public static final int HEIGHT = 38;
    /** Where that part of the box starts, just under its line. */
    public static final int TOP = 143;
    private static final int BOX_WIDTH = 128;
    private static final int BOX_HEIGHT = 196;
    private static final ResourceLocation BOX = new ResourceLocation("prototype_pain", "textures/gui/info_box.png");
    private static final String[] HEART = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
    private static final Pulse PULSE = new Pulse();
    private static final HeartLine LINE = new HeartLine(PULSE);
    private static Player patient;
    private static float pressure;

    private HeartSection() {}

    /** The buttons for splints, shrapnel and so on start right under the box. */
    static void makeRoom(HealthScreen screen) {
        HealthScreenAccessor menu = (HealthScreenAccessor) screen;
        int below = BOX_HEIGHT + HEIGHT + 2;
        boolean fits = screen.height >= below + 4 * 16;
        menu.injuryAdaptation$setListStartX(fits ? 1 : BOX_WIDTH + 2);
        menu.injuryAdaptation$setListStartY(fits ? below : below - 4 * 16);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(Minecraft.getInstance().screen instanceof HealthScreen)) return;
        Player target = WoundMenu.target();
        if (target == null) return;
        if (target != patient) {
            LINE.clear();
            pressure = -1;
        }
        patient = target;
        boolean fresh = pressure < 0;
        PlayerHealthData health = Wounds.health(target).orElse(null);
        PULSE.tick(target, health);
        float now = health == null || Pulse.hasStopped(target, health) ? 0 : Heart.pressure(health);
        pressure = fresh ? now : Mth.lerp(0.08F, pressure, now);
    }

    public static void draw(GuiGraphics graphics, boolean dimmed) {
        // More of the box's own empty background, and another line below.
        graphics.blit(BOX, 0, TOP, BOX_WIDTH, HEIGHT - 2, 0, TOP + 1, BOX_WIDTH, 1, BOX_WIDTH, BOX_HEIGHT);
        graphics.blit(BOX, 0, TOP + HEIGHT - 2, BOX_WIDTH, 2, 0, TOP - 2, BOX_WIDTH, 2, BOX_WIDTH, BOX_HEIGHT);
        Player target = WoundMenu.target();
        PlayerHealthData health = target == null ? null : Wounds.health(target).orElse(null);
        if (health == null) return;
        var font = Minecraft.getInstance().font;
        long time = Util.getMillis();
        Heart.Stage stage = Heart.stage(health);
        int rate = Pulse.hasStopped(target, health) ? 0 : Math.round(PULSE.rate() > 0 ? PULSE.rate() : health.getBPM());
        boolean bad = stage != Heart.Stage.NORMAL || rate < 45 || rate > 140;
        int color = dimmed ? bad ? 0xFF770000 : 0xFF777777 : bad ? 0xFFFF3030 : 0xFFFFFFFF;
        // Swells with every beat, trembles while fibrillating.
        double beat = rate == 0 ? 1 : time % (60000.0 / rate) / (60000.0 / rate);
        int swell = rate > 0 && (stage.ordinal() >= Heart.Stage.FIBRILLATING.ordinal() ? time / 45 % 2 == 0 : beat < 0.22) ? 1 : 0;
        int x = 8;
        int y = TOP + 5;
        for (int row = 0; row < HEART.length; row++) {
            for (int column = 0; column < 7; column++) {
                if (HEART[row].charAt(column) != '#') continue;
                graphics.fill(x + column, y + row - swell, x + column + 1, y + row - swell + 1, rate == 0 ? 0xFF6A6A6A : dimmed ? 0xFF8A8A8A : row + column < 4 && column < 3 ? 0xFFFFFFFF : row > 3 || column == 6 ? 0xFFC9C9C9 : 0xFFF2F2F2);
            }
        }
        if (!bad || time / 160 % 2 != 0) graphics.drawString(font, String.valueOf(rate), x + 11, y - 1, color);
        graphics.pose().pushPose();
        graphics.pose().translate(x + 11, y + 9, 0);
        graphics.pose().scale(0.7F, 0.7F, 1);
        graphics.drawString(font, "BPM", 0, 0, color);
        graphics.pose().popPose();
        int upper = Math.round(Math.max(0, pressure));
        boolean badPressure = upper < 85 || upper > 160;
        graphics.pose().pushPose();
        graphics.pose().translate(x, TOP + 25, 0);
        graphics.pose().scale(0.7F, 0.7F, 1);
        graphics.drawString(font, Component.translatable("gui.injury_adaptation.pressure", upper, Math.round(Heart.lowerPressure(upper))), 0, 0,
                badPressure ? dimmed ? 0xFF770000 : 0xFFFF3030 : dimmed ? 0xFF777777 : 0xFFDDDDDD);
        graphics.pose().popPose();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, -499);
        LINE.draw(graphics, 82, TOP + 15, 1, 38, 9, 1, color & 0xFFFFFF, 1);
        graphics.pose().popPose();
    }
}
