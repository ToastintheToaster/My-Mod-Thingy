package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.temperature.Insulation;
import net.adinvas.prototype_pain.limbs.ThermalArmorHandler;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ThermalArmorHandler.class, remap = false)
public abstract class ThermalArmorHandlerMixin {
    @Inject(method = "computeThermalValue", at = @At("RETURN"), cancellable = true)
    private static void injuryAdaptation$warmMaterials(Item item, Level level, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Insulation.improve(item, level, cir.getReturnValue()));
    }
}
