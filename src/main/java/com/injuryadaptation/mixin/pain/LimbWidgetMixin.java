package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.client.WoundMenu;
import net.adinvas.prototype_pain.client.gui.LimbWidget;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The static goes over all limbs, but under the symbols for bleeding, infection, splints and so on. */
@Mixin(value = LimbWidget.class, remap = false)
public abstract class LimbWidgetMixin {
    @Shadow @Final private Limb limb;

    // The health menu draws the limbs first and then everyone's symbols, starting with this arm.
    @Inject(method = "renderSprites", at = @At("HEAD"))
    private void injuryAdaptation$static(GuiGraphics graphics, CallbackInfo ci) {
        if (limb == Limb.RIGHT_ARM) WoundMenu.drawStatic(graphics);
    }
}
