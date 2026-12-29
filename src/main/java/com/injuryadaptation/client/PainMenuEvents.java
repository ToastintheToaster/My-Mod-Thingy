package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import net.adinvas.prototype_pain.Keybinds;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Adds the hand button to the health menu and makes the menu view-only while unconscious. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class PainMenuEvents {
    private static boolean keyWasDown;
    private static int reopenDelay;
    private static boolean pressReachedMenu;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean down = Keybinds.OPEN_PAIN_GUI.isDown();
        if (mc.screen != null) {
            // Stops the key press that closes the menu from opening it again.
            reopenDelay = 5;
        } else if (reopenDelay > 0) {
            reopenDelay--;
        } else if (down && !keyWasDown && mc.player.isAlive() && PainBridge.isUnconscious(mc.player)) {
            mc.setScreen(new UnconsciousHealthScreen(mc.player));
        }
        keyWasDown = down;
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof HealthScreen screen) {
            // Just right of the info panel, which fills x 0 to 128.
            event.addListener(new WorkingHandButton(screen, 130, 1));
        }
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof HealthScreen)) return;
        boolean blocked = isUnconscious();
        if (blocked) event.setCanceled(true);
        pressReachedMenu = !blocked;
    }

    @SubscribeEvent
    public static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!(event.getScreen() instanceof HealthScreen screen) || !isUnconscious()) return;
        event.setCanceled(true);
        if (pressReachedMenu) {
            // Passed out while dragging an item: rebuild the menu so the drag is dropped.
            pressReachedMenu = false;
            screen.resize(Minecraft.getInstance(), screen.width, screen.height);
        }
    }

    /** Covers attacking, mining and using items or blocks in the world. */
    @SubscribeEvent
    public static void onWorldInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (isUnconscious()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static boolean isUnconscious() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && PainBridge.isUnconscious(mc.player);
    }

    private PainMenuEvents() {}
}
