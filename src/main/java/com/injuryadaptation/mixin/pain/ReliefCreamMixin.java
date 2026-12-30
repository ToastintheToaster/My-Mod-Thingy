package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.fluid_system.MedicalEffects;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Relief cream's effect on skin, whichever bottle it came from. It is an unnamed class, so its number
 * may change in another version of Prototype: Pain; then this is skipped instead of failing.
 */
@Mixin(targets = "net.adinvas.prototype_pain.fluid_system.MedicalEffects$13", remap = false)
public abstract class ReliefCreamMixin {
    @Inject(method = "applyOnSkin", at = @At("HEAD"), require = 0)
    private void injuryAdaptation$treat(ServerPlayer player, float millilitres, Limb limb, CallbackInfo ci) {
        if ((Object) this == MedicalEffects.RELIEF_CREAM && limb != null) {
            Wounds.health(player).ifPresent(health -> Wounds.treatWithCream(health, limb, millilitres));
        }
    }
}
