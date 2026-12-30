package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.client.LimbInBox;
import net.adinvas.prototype_pain.client.gui.HealthInfoBoxWidget;
import net.adinvas.prototype_pain.limbs.Limb;
import org.spongepowered.asm.mixin.Mixin;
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

    @Override
    public Limb injuryAdaptation$shownLimb() {
        return injuryAdaptation$limb;
    }
}
