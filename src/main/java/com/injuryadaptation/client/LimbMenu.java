package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.mixin.pain.HealthScreenAccessor;
import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.List;
import java.util.Optional;
import net.adinvas.prototype_pain.PlayerHealthProvider;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.client.gui.LimbWidget;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Health menu additions: missing limbs, fitting prosthetics, and the protection panel. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class LimbMenu {
    private static final int PANEL_X = 130;
    private static final int PANEL_Y = 19;
    private static final int PANEL_WIDTH = 60;
    private static final int LINE = 10;
    /** Damage of a solid hit, used to turn armor into one percentage. */
    private static final float SAMPLE_HIT = 6.0F;

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof HealthScreen screen) || screen.BGmode) return;
        Player target = ((HealthScreenAccessor) screen).injuryAdaptation$getTarget();
        Prosthetics.Holder data = target == null ? null : Prosthetics.data(target).orElse(null);
        if (data == null) return;
        GuiGraphics graphics = event.getGuiGraphics();

        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof LimbWidget widget)) continue;
            ItemStack fitted = Prosthetics.covering(data, widget.getLimb());
            if (!fitted.isEmpty()) {
                drawProsthetic(graphics, widget, fitted);
            } else if (data.injuryAdaptation$isMissing(widget.getLimb())) {
                graphics.renderOutline(widget.getX() + 1, widget.getY() + 1, widget.getWidth() - 2,
                        widget.getHeight() - 2, 0x60FFFFFF);
            }
        }
        drawProtection(graphics, target);

        LimbWidget hovered = missingLimbAt(screen, data, event.getMouseX(), event.getMouseY());
        if (hovered != null) {
            graphics.renderTooltip(Minecraft.getInstance().font, tooltip(data, hovered.getLimb(), target),
                    Optional.empty(), event.getMouseX(), event.getMouseY());
        }
    }

    private static List<Component> tooltip(Prosthetics.Holder data, Limb limb, Player target) {
        Player viewer = Minecraft.getInstance().player;
        ItemStack fitted = Prosthetics.covering(data, limb);
        if (!fitted.isEmpty()) {
            List<Component> lines = new java.util.ArrayList<>();
            lines.add(fitted.getHoverName());
            if (ProstheticItem.condition(fitted) < ProstheticItem.WHOLE) {
                String kind = ((ProstheticItem) fitted.getItem()).tier().name().toLowerCase(java.util.Locale.ROOT);
                lines.add(Component.translatable("tooltip.injury_adaptation.prosthetic.condition", Math.max(1, Math.round(ProstheticItem.condition(fitted)))));
                lines.add(Prosthetics.findMaterial(viewer, fitted).isEmpty() ? Component.translatable("message.injury_adaptation.repair.material." + kind)
                        : Component.translatable("gui.injury_adaptation.prosthetic.repair"));
            }
            if (target == viewer) lines.add(Component.translatable("gui.injury_adaptation.prosthetic.remove"));
            return lines;
        }
        ItemStack carried = Prosthetics.findCarried(viewer);
        return List.of(Component.translatable("gui.injury_adaptation.limb_missing"), carried.isEmpty()
                ? Component.translatable("gui.injury_adaptation.prosthetic.none")
                : Component.translatable("gui.injury_adaptation.prosthetic.fit", carried.getHoverName()));
    }

    private static void drawProsthetic(GuiGraphics graphics, LimbWidget widget, ItemStack fitted) {
        TextureAtlasSprite sprite = ProstheticModel.sprite(fitted);
        for (int x = 0; x < widget.getWidth(); x += 16) {
            for (int y = 0; y < widget.getHeight(); y += 16) {
                graphics.blit(widget.getX() + x, widget.getY() + y, 0, 16, 16, sprite);
            }
        }
        int cracks = ProstheticItem.cracks(fitted);
        if (cracks >= 0) {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            for (int x = 0; x < widget.getWidth(); x += 16) {
                for (int y = 0; y < widget.getHeight(); y += 16) {
                    graphics.blit(ProstheticModel.crackTexture(cracks), widget.getX() + x, widget.getY() + y, 0, 0, Math.min(16, widget.getWidth() - x), Math.min(16, widget.getHeight() - y), 16, 16);
                }
            }
        }
        graphics.renderOutline(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), 0xFF000000);
    }

    private static void drawProtection(GuiGraphics graphics, Player target) {
        PlayerHealthData health = target.getCapability(PlayerHealthProvider.PLAYER_HEALTH_DATA).resolve().orElse(null);
        if (health == null) return;
        Font font = Minecraft.getInstance().font;
        Limb[] limbs = {Limb.HEAD, Limb.CHEST, Limb.LEFT_ARM, Limb.LEFT_LEG, Limb.LEFT_FOOT};
        String[] names = {"head", "chest", "arms", "legs", "feet"};
        int height = LINE * (limbs.length + 1) + 5;
        graphics.fill(PANEL_X, PANEL_Y, PANEL_X + PANEL_WIDTH, PANEL_Y + height, 0xFF000000);
        graphics.renderOutline(PANEL_X, PANEL_Y, PANEL_WIDTH, height, 0xFFFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("gui.injury_adaptation.protection"),
                PANEL_X + PANEL_WIDTH / 2, PANEL_Y + 3, 0xFFFFFFFF);
        for (int i = 0; i < limbs.length; i++) {
            int y = PANEL_Y + 4 + LINE * (i + 1);
            // Prototype: Pain's own armor maths, so the number matches what a hit really does.
            float taken = health.applyLocationalArmor(limbs[i], SAMPLE_HIT, target, false, false, false, false);
            int percent = Math.round((1.0F - taken / SAMPLE_HIT) * 100.0F);
            int color = percent >= 45 ? 0xFF7BD66B : percent >= 20 ? 0xFFE8D44D : 0xFFB0B0B0;
            graphics.drawString(font, Component.translatable("gui.injury_adaptation.protection." + names[i]),
                    PANEL_X + 4, y, 0xFFFFFFFF, false);
            String value = percent + "%";
            graphics.drawString(font, value, PANEL_X + PANEL_WIDTH - 3 - font.width(value), y, color, false);
        }
    }

    /** Left-click an empty spot to fit a prosthetic, right-click a fitted one to take it off. */
    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof HealthScreen screen) || screen instanceof BodyScreen || screen.BGmode || event.getButton() > 1) return;
        Player viewer = Minecraft.getInstance().player;
        Player target = ((HealthScreenAccessor) screen).injuryAdaptation$getTarget();
        Prosthetics.Holder data = target == null ? null : Prosthetics.data(target).orElse(null);
        if (data == null || viewer == null || PainBridge.isUnconscious(viewer)) return;
        LimbWidget widget = missingLimbAt(screen, data, event.getMouseX(), event.getMouseY());
        if (widget == null) return;
        boolean fitted = !Prosthetics.covering(data, widget.getLimb()).isEmpty();
        boolean remove = event.getButton() == 1;
        if (fitted && !remove) {
            ItemStack stack = Prosthetics.covering(data, widget.getLimb());
            if (ProstheticItem.condition(stack) < ProstheticItem.WHOLE && !Prosthetics.findMaterial(viewer, stack).isEmpty()) {
                RepairScreen.open(target, widget.getLimb(), net.minecraft.world.InteractionHand.MAIN_HAND);
                event.setCanceled(true);
            }
            return;
        }
        if (fitted == remove && (!remove || target == viewer)) {
            Network.requestProsthetic(target, widget.getLimb(), remove);
            event.setCanceled(true);
        }
    }

    @Nullable
    private static LimbWidget missingLimbAt(HealthScreen screen, Prosthetics.Holder data, double x, double y) {
        for (GuiEventListener child : screen.children()) {
            // isMouseOver ignores hidden widgets, and missing limbs are hidden.
            if (child instanceof LimbWidget widget && data.injuryAdaptation$isMissing(widget.getLimb())
                    && x >= widget.getX() && x < widget.getX() + widget.getWidth()
                    && y >= widget.getY() && y < widget.getY() + widget.getHeight()) {
                return widget;
            }
        }
        return null;
    }

    private LimbMenu() {}
}
