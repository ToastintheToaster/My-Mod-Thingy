package com.injuryadaptation.mixin;

import com.injuryadaptation.WorkingHand;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Raises both arms while hanging from a ledge. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;

    private PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void injuryAdaptation$hang(T entity, float swing, float swingAmount, float age, float yaw, float pitch,
            CallbackInfo ci) {
        if (entity instanceof WorkingHand.Holder holder && holder.injuryAdaptation$isHanging()) {
            rightArm.xRot = leftArm.xRot = -2.9F;
            rightArm.yRot = leftArm.yRot = 0.0F;
            rightArm.zRot = leftArm.zRot = 0.0F;
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }
}
