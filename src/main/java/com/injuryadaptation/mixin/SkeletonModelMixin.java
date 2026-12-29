package com.injuryadaptation.mixin;

import com.injuryadaptation.fnp.MobGun;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skeletons aim guns instead of raising their arms to punch, and lower them to reload. */
@Mixin(SkeletonModel.class)
public abstract class SkeletonModelMixin<T extends Mob & RangedAttackMob> extends HumanoidModel<T> {
    private SkeletonModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Mob;FFFFF)V", at = @At("RETURN"))
    private void injuryAdaptation$gunPose(T mob, float swing, float swingAmount, float age, float yaw, float pitch,
            CallbackInfo ci) {
        if (!mob.isAggressive() || MobGun.of(mob.getMainHandItem()) == null) return;
        boolean right = mob.getMainArm() == HumanoidArm.RIGHT;
        if (mob.getOffhandItem().isEmpty()) {
            AnimationUtils.animateCrossbowHold(rightArm, leftArm, head, right);
        } else {
            AnimationUtils.animateCrossbowCharge(rightArm, leftArm, mob, right);
        }
    }
}
