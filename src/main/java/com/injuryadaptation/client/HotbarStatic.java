package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.wounds.Wounds;
import com.mojang.blaze3d.systems.RenderSystem;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Bad reception on the hotbar: the frame around a held item turns red and noisy with the hand that holds it, and a thin
 * veil of static lies over everything at the bottom of the screen as consciousness fades. It never hides what is below.
 */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class HotbarStatic {
    private static final int LEVELS = 8;
    private static final int SIZE = 64;
    private static final int THICK = 3;
    /** Over the items, their counts and their durability bars. */
    private static final float ABOVE_ITEMS = 300;
    private static final int SCRAMBLE_TICKS = 24;
    /** Consciousness at which it starts, and at which nothing can be made out any more. */
    private static final float CLEAR = 92;
    private static final float GONE = 14;
    private static final ResourceLocation[] NOISE = new ResourceLocation[LEVELS];

    static {
        for (int i = 0; i < LEVELS; i++) NOISE[i] = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/gui/noise_" + i + ".png");
    }

    /** How see-through it is, at its worst. */
    private static final float VEIL = 0.24F;
    private static final float FRAME = 0.25F;
    /** Even then, most of the picture stays. */
    private static final float MOST = 0.5F;

    private static int scramble;

    private HotbarStatic() {}

    /** Covers the moment when the inventory gets mixed up. */
    static void scramble() {
        scramble = SCRAMBLE_TICKS;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && scramble > 0 && !Minecraft.getInstance().isPaused()) scramble--;
    }

    /** 0 for a healthy hand, 1 for one that is gone. The arm counts too, but less. */
    public static float damage(LocalPlayer player, HumanoidArm side) {
        boolean left = side == HumanoidArm.LEFT;
        float hand = 1 - PainBridge.condition(player, left ? Limb.LEFT_HAND : Limb.RIGHT_HAND);
        float arm = 1 - PainBridge.condition(player, left ? Limb.LEFT_ARM : Limb.RIGHT_ARM);
        return Mth.clamp(Math.max(hand, hand * 0.7F + arm * 0.5F), 0, 1);
    }

    /** 0 while wide awake, 1 when out cold. */
    public static float fading(LocalPlayer player) {
        float awake = Wounds.health(player).map(health -> health.getContiousness()).orElse(100F);
        return Mth.clamp((CLEAR - awake) / (CLEAR - GONE), 0, 1);
    }

    @SubscribeEvent
    public static void onHotbar(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int middle = graphics.guiWidth() / 2;
        int bottom = graphics.guiHeight();
        HumanoidArm main = mc.options.mainHand().get();
        boolean offhand = !player.getInventory().offhand.get(0).isEmpty();
        int offhandLeft = offhandLeft(middle);

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_ITEMS);
        frame(graphics, middle - 92 + player.getInventory().selected * 20, bottom - 23, 24, 22, damage(player, main), 11);
        if (offhand) frame(graphics, offhandLeft, bottom - 23, 22, 22, damage(player, main.getOpposite()), 23);
        graphics.pose().popPose();
    }

    private static int offhandLeft(int middle) {
        return Minecraft.getInstance().options.mainHand().get() == HumanoidArm.RIGHT ? middle - 120 : middle + 98;
    }

    /** After the darkness of passing out, which would swallow it. */
    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.options.hideGui) return;
        float awake = fading(player);
        float fading = Math.max(awake, scramble / (float) SCRAMBLE_TICKS);
        if (fading <= 0) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int middle = graphics.guiWidth() / 2;
        int bottom = graphics.guiHeight();
        // Dimmer along with the rest of the world.
        float light = 1 - 0.55F * awake;
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_ITEMS);
        RenderSystem.disableDepthTest();
        float amount = fading * MOST;
        float veil = VEIL * (0.35F + 0.65F * fading);
        noise(graphics, middle - 91, bottom - 22, 182, 22, amount, 37, light, light, light, veil);
        if (!player.getInventory().offhand.get(0).isEmpty()) noise(graphics, offhandLeft(middle), bottom - 22, 22, 22, amount, 41, light, light, light, veil);
        if (mc.gameMode != null && mc.gameMode.canHurtPlayer()) {
            // Experience, then oxygen and pain on the left and hunger on the right.
            if (mc.gameMode.hasExperience()) noise(graphics, middle - 91, bottom - 29, 182, 5, amount, 43, light, light, light, veil);
            noise(graphics, middle - 91, bottom - 40, 81, 10, amount, 47, light, light, light, veil);
            noise(graphics, middle + 10, bottom - 40, 81, 10, amount, 53, light, light, light, veil);
        }
        RenderSystem.enableDepthTest();
        graphics.pose().popPose();
    }

    private static void frame(GuiGraphics graphics, int x, int y, int width, int height, float damage, int salt) {
        if (damage < 0.04F) return;
        int tint = (int) (20 + 62 * damage) << 24 | 0xC01010;
        int[][] sides = {{x, y, width, THICK}, {x, y + height - THICK, width, THICK},
                {x, y + THICK, THICK, height - 2 * THICK}, {x + width - THICK, y + THICK, THICK, height - 2 * THICK}};
        for (int i = 0; i < sides.length; i++) {
            int[] side = sides[i];
            graphics.fill(side[0], side[1], side[0] + side[2], side[1] + side[3], tint);
            noise(graphics, side[0], side[1], side[2], side[3], damage * MOST, salt + i, 1, 0.2F, 0.16F, FRAME);
            // Dark specks, so that it reads as static and not only as red.
            noise(graphics, side[0], side[1], side[2], side[3], damage * 0.35F, salt + i + 90, 0.12F, 0, 0, FRAME);
        }
        // Badly hurt hands also lose the picture inside the frame a little.
        if (damage > 0.5F) noise(graphics, x + THICK, y + THICK, width - 2 * THICK, height - 2 * THICK, (damage - 0.5F) * 0.4F, salt + 7, 0.9F, 0.15F, 0.1F, FRAME * 0.7F);
    }

    /** Covers about as much of the area as the amount says, somewhere else in the noise every few moments. */
    private static void noise(GuiGraphics graphics, int x, int y, int width, int height, float amount, int salt,
            float red, float green, float blue, float alpha) {
        int level = Mth.clamp(Mth.ceil(amount * LEVELS) - 1, 0, LEVELS - 1);
        long frame = Util.getMillis() / (long) Mth.lerp(amount, 170, 80);
        int u = Math.abs(Mth.murmurHash3Mixer((int) (frame * 31 + salt)) % SIZE);
        int v = Math.abs(Mth.murmurHash3Mixer((int) (frame * 31 + salt + 7)) % SIZE);
        RenderSystem.enableBlend();
        graphics.setColor(red, green, blue, alpha);
        graphics.blit(NOISE[level], x, y, u, v, width, height, SIZE, SIZE);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}
