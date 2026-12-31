package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.client.MoodleMotion;
import net.adinvas.prototype_pain.client.moodles.AbstractMoodleVisual;
import net.adinvas.prototype_pain.client.moodles.MoodleStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Status icons tremble, float when critical, and trail a proper ribbon. */
@Mixin(value = AbstractMoodleVisual.class, remap = false)
public abstract class MoodleMixin {
    @Shadow
    public abstract MoodleStatus getMoodleStatus();

    @Inject(method = "render", at = @At("HEAD"))
    private void injuryAdaptation$move(Player target, GuiGraphics graphics, float partialTicks, int x, int y, CallbackInfo ci) {
        graphics.pose().pushPose();
        MoodleMotion.move(graphics, getMoodleStatus(), x, y);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void injuryAdaptation$back(Player target, GuiGraphics graphics, float partialTicks, int x, int y, CallbackInfo ci) {
        graphics.pose().popPose();
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/client/gui/GuiGraphics;fillGradient(IIIIII)V"))
    private void injuryAdaptation$ribbon(GuiGraphics graphics, int left, int top, int right, int bottom, int faded, int color) {
        MoodleMotion.ribbon(graphics, (left + right) / 2.0F, bottom, color);
    }
}
