package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.item.usable.IcePackItem;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IcePackItem.class, remap = false)
public abstract class IcePackItemMixin {
    @Inject(method = "onMedicalUse", at = @At("HEAD"))
    private void injuryAdaptation$treat(Limb limb, ServerPlayer source, ServerPlayer target, ItemStack stack,
            CallbackInfoReturnable<ItemStack> cir) {
        if (limb != null) Wounds.health(target).ifPresent(health -> Wounds.useIcePack(health, limb));
    }
}
