package com.injuryadaptation.mixin.pain;

import net.adinvas.prototype_pain.client.moodles.MoodleController;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MoodleHud draws them instead, after all screen effects. */
@Mixin(value = MoodleController.class, remap = false)
public abstract class MoodleControllerMixin {
    @Inject(method = "onRenderOverlay", at = @At("HEAD"), cancellable = true)
    private static void injuryAdaptation$later(RenderGuiOverlayEvent.Post event, CallbackInfo ci) {
        ci.cancel();
    }
}
