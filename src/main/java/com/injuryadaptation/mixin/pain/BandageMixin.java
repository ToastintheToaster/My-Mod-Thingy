package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.look.Looks;
import net.adinvas.prototype_pain.item.bandages.AlganiteDressingItem;
import net.adinvas.prototype_pain.item.bandages.DressingItem;
import net.adinvas.prototype_pain.item.bandages.MedicalGauzeItem;
import net.adinvas.prototype_pain.item.bandages.OldRagItem;
import net.adinvas.prototype_pain.item.bandages.PlasticDressingItem;
import net.adinvas.prototype_pain.item.bandages.RippedDressingItem;
import net.adinvas.prototype_pain.item.bandages.SterilizedDressingItem;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dressings stay visible on the limb they were wrapped around. */
@Mixin(value = {DressingItem.class, SterilizedDressingItem.class, PlasticDressingItem.class, AlganiteDressingItem.class,
        MedicalGauzeItem.class, RippedDressingItem.class, OldRagItem.class}, remap = false)
public abstract class BandageMixin {
    @Inject(method = "useMinigameAction", at = @At("HEAD"))
    private void injuryAdaptation$show(float amount, Player target, Limb limb, CallbackInfo ci) {
        Object self = this;
        Looks.bandage(target, limb, self instanceof OldRagItem || self instanceof RippedDressingItem);
    }
}
