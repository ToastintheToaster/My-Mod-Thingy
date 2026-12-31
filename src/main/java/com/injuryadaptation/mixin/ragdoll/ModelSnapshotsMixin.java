package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.PackBodies;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = ClientModelSnapshots.class, remap = false)
public abstract class ModelSnapshotsMixin {
    @Inject(method = "capture", at = @At("HEAD"))
    private static void injuryAdaptation$remember(LivingEntity entity, Object model, CallbackInfo ci) {
        PackBodies.remember(entity, model);
    }
}
