package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.client.face.FacesScreen;
import com.injuryadaptation.client.sound.SoundsScreen;
import com.injuryadaptation.mixin.pain.HealthScreenAccessor;
import com.injuryadaptation.wounds.Amputation;
import com.injuryadaptation.wounds.Wounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.client.gui.ItemWidget;
import net.adinvas.prototype_pain.client.gui.LimbWidget;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Health menu: static over burnt and frostbitten limbs, dragging a sword onto a limb, and the sounds button. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class WoundMenu {
    private static final int INFECTION_WORTH_CUTTING = 60;

    @Nullable private static HealthScreen shown;

    private WoundMenu() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof HealthScreen screen)) return;
        shown = screen;
        HeartSection.makeRoom(screen);
        // Right of the working hand button, or below it when the window is too narrow.
        boolean fits = screen.width >= 360;
        event.addListener(Button.builder(Component.literal("\u266A"), b -> {
            if (!screen.BGmode) Minecraft.getInstance().setScreen(new SoundsScreen(screen));
        }).bounds(fits ? 260 : 130, fits ? 1 : 86, 16, 16).tooltip(Tooltip.create(Component.translatable("gui.injury_adaptation.sounds.open"))).build());
        event.addListener(Button.builder(Component.translatable("gui.injury_adaptation.faces.button"), b -> {
            if (!screen.BGmode) Minecraft.getInstance().setScreen(new FacesScreen(screen));
        }).bounds(fits ? 278 : 148, fits ? 1 : 86, 42, 16).tooltip(Tooltip.create(Component.translatable("gui.injury_adaptation.faces.open"))).build());
        boolean wide = screen.width >= 376;
        event.addListener(Button.builder(Component.translatable("gui.injury_adaptation.options.button"), b -> {
            if (!screen.BGmode) Minecraft.getInstance().setScreen(new OptionsScreen(screen));
        }).bounds(wide ? 322 : 130, wide ? 1 : 104, 48, 16).build());
    }

    // Before the tooltips LimbMenu draws.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof HealthScreen screen)) return;
        Player target = ((HealthScreenAccessor) screen).injuryAdaptation$getTarget();
        PlayerHealthData health = target == null ? null : Wounds.health(target).orElse(null);
        if (health == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        LimbWidget hovered = null;
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof LimbWidget widget) || widget.isAmputated()) continue;
            if (widget.isMouseOver(event.getMouseX(), event.getMouseY())) hovered = widget;
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof LimbInBox box && box.injuryAdaptation$shownLimb() != null) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, HeartSection.HEIGHT, 0);
                CapBars.draw(graphics, health, box.injuryAdaptation$shownLimb());
                graphics.pose().popPose();
            }
        }
        if (screen.BGmode || hovered == null) return;

        Limb limb = hovered.getLimb();
        List<Component> lines = new ArrayList<>();
        ItemWidget dragged = draggedBlade(screen);
        if (dragged != null) {
            String refusal = Amputation.refusal(Minecraft.getInstance().player, target, limb, handHolding(dragged.getStack()));
            lines.add(refusal == null ? Component.translatable("gui.injury_adaptation.amputate.drop").withStyle(ChatFormatting.RED)
                    : Component.translatable("gui.injury_adaptation.amputate.no." + refusal).withStyle(ChatFormatting.GRAY));
            if (refusal == null && health.getLimbInfection(limb) >= INFECTION_WORTH_CUTTING) {
                lines.add(Component.translatable("gui.injury_adaptation.amputate.infected").withStyle(ChatFormatting.YELLOW));
            }
        } else {
            float burn = Wounds.burn(health, limb);
            float frost = Wounds.frostbite(health, limb);
            if (burn >= 1) lines.add(Component.translatable("gui.injury_adaptation.burn", Math.round(burn)).withStyle(ChatFormatting.RED));
            if (frost >= 1) lines.add(Component.translatable("gui.injury_adaptation.frostbite", Math.round(frost)).withStyle(ChatFormatting.AQUA));
            if (burn >= 1) lines.add(Component.translatable("gui.injury_adaptation.burn.treat").withStyle(ChatFormatting.GRAY));
            if (frost >= 1) lines.add(Component.translatable("gui.injury_adaptation.frostbite.treat").withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) {
            graphics.renderTooltip(Minecraft.getInstance().font, lines, Optional.empty(), event.getMouseX(), event.getMouseY() + 12);
        }
    }

    /** The minigames draw the menu behind them, so this can't rely on it being the open screen. */
    public static void drawStatic(GuiGraphics graphics) {
        Player target = shown == null ? null : ((HealthScreenAccessor) shown).injuryAdaptation$getTarget();
        PlayerHealthData health = target == null ? null : Wounds.health(target).orElse(null);
        if (health == null) return;
        for (GuiEventListener child : shown.children()) {
            if (!(child instanceof LimbWidget widget) || widget.isAmputated()) continue;
            drawStatic(graphics, widget, WoundStatic.Kind.BURN, Wounds.burn(health, widget.getLimb()));
            drawStatic(graphics, widget, WoundStatic.Kind.FROST, Wounds.frostbite(health, widget.getLimb()));
        }
    }

    @Nullable
    static Player target() {
        return shown == null ? null : ((HealthScreenAccessor) shown).injuryAdaptation$getTarget();
    }

    private static void drawStatic(GuiGraphics graphics, LimbWidget widget, WoundStatic.Kind kind, float severity) {
        if (severity < 1) return;
        int salt = widget.getLimb().ordinal() * 13 + kind.ordinal() * 7;
        if (widget.getLimb() == Limb.HEAD) {
            WoundStatic.drawOnFace(graphics, kind, widget.getX() + 2, widget.getY() + 2, widget.getWidth() - 4, widget.getHeight() - 4, severity, salt);
        } else {
            WoundStatic.drawOnLimb(graphics, kind, widget.getX() + 1, widget.getY() + 1, widget.getWidth() - 2, widget.getHeight() - 2, severity, salt);
        }
    }

    /** Letting go of a sword over a limb starts the minigame. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!(event.getScreen() instanceof HealthScreen screen) || screen.BGmode) return;
        ItemWidget dragged = draggedBlade(screen);
        Player player = Minecraft.getInstance().player;
        Player target = ((HealthScreenAccessor) screen).injuryAdaptation$getTarget();
        if (dragged == null || player == null || target == null || PainBridge.isUnconscious(player)) return;
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof LimbWidget widget) || !widget.isMouseOver(event.getMouseX(), event.getMouseY())) continue;
            InteractionHand hand = handHolding(dragged.getStack());
            dragged.onRelease(event.getMouseX(), event.getMouseY());
            screen.setDragging(false);
            event.setCanceled(true);
            if (Amputation.refusal(player, target, widget.getLimb(), hand) == null) {
                Minecraft.getInstance().setScreen(new AmputationScreen(screen, target, widget.getLimb(), hand));
            }
            return;
        }
    }

    @Nullable
    private static ItemWidget draggedBlade(HealthScreen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof ItemWidget item && item.isDragging() && item.getStack() != null
                    && Amputation.isBlade(item.getStack())) return item;
        }
        return null;
    }

    private static InteractionHand handHolding(ItemStack stack) {
        Player player = Minecraft.getInstance().player;
        return player.getMainHandItem() == stack || ItemStack.matches(player.getMainHandItem(), stack)
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }
}
