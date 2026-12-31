package com.injuryadaptation.mixin.pain;

import net.adinvas.prototype_pain.client.overlays.ovr.ContiousnessOverlay;
import net.adinvas.prototype_pain.client.overlays.ovr.ReducedContiousnessOverlay;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

/** The circle in LifeCircle takes the place of the "give up" line and the brain bar. */
@Mixin(value = {ContiousnessOverlay.class, ReducedContiousnessOverlay.class}, remap = false)
public abstract class PassedOutOverlayMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void injuryAdaptation$noText(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {}

    @Redirect(method = "render", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"),
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=textures/gui/icons/brain.png")))
    private void injuryAdaptation$noBrain(GuiGraphics graphics, ResourceLocation texture, int x, int y, float u, float v,
            int width, int height, int textureWidth, int textureHeight) {}

    @Redirect(method = "render", at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"),
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=textures/gui/icons/brain.png")))
    private void injuryAdaptation$noBar(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {}
}
