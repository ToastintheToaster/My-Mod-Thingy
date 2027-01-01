package com.deeperslate.mixin;

import com.deeperslate.client.Held;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players in a Reacher's grip hang there, kick and get pulled apart. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void deeperslate$held(LivingEntity entity, float swing, float swingAmount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity.getVehicle() != null) Held.pose((PlayerModel<?>) (Object) this, entity, age);
    }
}
