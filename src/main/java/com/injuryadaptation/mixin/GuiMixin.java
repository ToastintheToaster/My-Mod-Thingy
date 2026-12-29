package com.injuryadaptation.mixin;

import com.injuryadaptation.WorkingHand;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the hotbar and offhand box showing the real slots while the working hand is switched. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"))
    private void injuryAdaptation$beforeHotbar(float partialTick, GuiGraphics graphics, CallbackInfo ci) {
        WorkingHand.drawingHotbar = true;
    }

    @Inject(method = "renderHotbar", at = @At("RETURN"))
    private void injuryAdaptation$afterHotbar(float partialTick, GuiGraphics graphics, CallbackInfo ci) {
        WorkingHand.drawingHotbar = false;
    }
}
