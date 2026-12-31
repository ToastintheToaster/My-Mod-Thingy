package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.client.HeartSection;
import com.injuryadaptation.client.LimbInBox;
import net.adinvas.prototype_pain.client.gui.HealthInfoBoxWidget;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HealthInfoBoxWidget.class, remap = false)
public abstract class HealthInfoBoxMixin implements LimbInBox {
    @Unique
    private Limb injuryAdaptation$limb;

    @Inject(method = "setLimbname", at = @At("HEAD"))
    private void injuryAdaptation$remember(Limb limb, CallbackInfo ci) {
        injuryAdaptation$limb = limb;
    }

    @Shadow private boolean BGMode;

    @Unique
    private boolean injuryAdaptation$inParts;

    // Drawn twice, once for each half, with the heart in between. Also under the name it has outside the workshop.
    @Inject(method = {"renderWidget", "m_87963_"}, at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$split(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (injuryAdaptation$inParts) return;
        ci.cancel();
        AbstractWidget self = (AbstractWidget) (Object) this;
        injuryAdaptation$inParts = true;
        graphics.enableScissor(0, 0, graphics.guiWidth(), HeartSection.TOP);
        self.render(graphics, mouseX, mouseY, partialTick);
        graphics.disableScissor();
        HeartSection.draw(graphics, BGMode);
        graphics.enableScissor(0, HeartSection.TOP + HeartSection.HEIGHT, graphics.guiWidth(), graphics.guiHeight());
        graphics.pose().pushPose();
        graphics.pose().translate(0, HeartSection.HEIGHT, 0);
        self.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
        graphics.disableScissor();
        injuryAdaptation$inParts = false;
    }

    @Override
    public Limb injuryAdaptation$shownLimb() {
        return injuryAdaptation$limb;
    }
}
