package com.injuryadaptation.mixin;

import com.injuryadaptation.fnp.MobGun;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skeletons swap bow and melee goals on every held item change. Reloading changes the offhand
 * while goals are running, so that swap would crash the game, and guns need neither goal.
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin {
    @Inject(method = "reassessWeaponGoal", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$keepGunGoal(CallbackInfo ci) {
        if (MobGun.of(((AbstractSkeleton) (Object) this).getMainHandItem()) != null) ci.cancel();
    }
}
