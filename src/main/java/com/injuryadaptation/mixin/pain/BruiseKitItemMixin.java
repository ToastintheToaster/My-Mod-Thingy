package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.item.bandages.BruiseKitItem;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BruiseKitItem.class, remap = false)
public abstract class BruiseKitItemMixin {
    @Inject(method = "useMinigameAction", at = @At("HEAD"))
    private void injuryAdaptation$treat(float amount, Player target, Limb limb, CallbackInfo ci) {
        if (limb != null) Wounds.health(target).ifPresent(health -> Wounds.treatWithKit(health, limb, amount));
    }
}
