package com.injuryadaptation.mixin;

import com.injuryadaptation.fnp.MobGun;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Pillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pillagers hold guns the way they hold crossbows. */
@Mixin(Pillager.class)
public abstract class PillagerMixin {
    @Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$gunPose(CallbackInfoReturnable<AbstractIllager.IllagerArmPose> cir) {
        Pillager self = (Pillager) (Object) this;
        if (MobGun.of(self.getMainHandItem()) == null) return;
        if (!self.getOffhandItem().isEmpty()) cir.setReturnValue(AbstractIllager.IllagerArmPose.CROSSBOW_CHARGE);
        else if (self.isAggressive()) cir.setReturnValue(AbstractIllager.IllagerArmPose.CROSSBOW_HOLD);
        else cir.setReturnValue(AbstractIllager.IllagerArmPose.NEUTRAL);
    }
}
