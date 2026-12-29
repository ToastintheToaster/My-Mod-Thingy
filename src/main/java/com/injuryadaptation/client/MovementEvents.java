package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class MovementEvents {
    private static final int BAR_WIDTH = 60;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();
        if (Climbing.lockMovement()) {
            input.forwardImpulse = 0.0F;
            input.leftImpulse = 0.0F;
        } else if (Swimming.applies(player)) {
            float ability = Swimming.horizontal(player);
            input.forwardImpulse *= ability;
            input.leftImpulse *= ability;
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof LocalPlayer player) {
            Swimming.tick(player);
            Climbing.tick(player);
        }
    }

    @SubscribeEvent
    public static void onNewPlayer(ClientPlayerNetworkEvent.Clone event) {
        Climbing.reset();
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        Climbing.reset();
    }

    /** Stamina bar under the crosshair; hidden when full. */
    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type() || Climbing.stamina >= Climbing.MAX_STAMINA) return;
        if (Minecraft.getInstance().options.hideGui) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int x = (graphics.guiWidth() - BAR_WIDTH) / 2;
        int y = graphics.guiHeight() / 2 + 14;
        float left = Climbing.stamina / Climbing.MAX_STAMINA;
        int color = left > 0.5F ? 0xFFE8D44D : left > 0.2F ? 0xFFE08A2C : 0xFFD03A2C;
        graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + 3, 0xB0000000);
        graphics.fill(x, y, x + Math.round(BAR_WIDTH * left), y + 2, color);
    }

    private MovementEvents() {}
}
