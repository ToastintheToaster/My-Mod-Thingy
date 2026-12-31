package com.injuryadaptation.mixin;

import com.injuryadaptation.client.LedgeHanging;
import com.injuryadaptation.client.RopeClimbing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players on a rope hold it hand over hand, with their feet around it. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightLeg;
    @Shadow public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void injuryAdaptation$rope(LivingEntity entity, float swing, float swingAmount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (LedgeHanging.isHanging(player)) {
            // Both hands on the edge; the legs hang and swing a little when moving along.
            float sway = Mth.sin((float) (player.getX() + player.getZ()) * 5) * 0.22F;
            rightArm.xRot = leftArm.xRot = -2.95F;
            rightArm.yRot = leftArm.yRot = 0;
            rightArm.zRot = 0.08F;
            leftArm.zRot = -0.08F;
            rightLeg.xRot = leftLeg.xRot = 0.12F;
            rightLeg.yRot = leftLeg.yRot = 0;
            rightLeg.zRot = 0.05F + sway;
            leftLeg.zRot = -0.05F + sway;
            return;
        }
        if (!RopeClimbing.isOnRope(player)) return;
        // Changes with height, so the hands only move while climbing.
        float reach = Mth.sin((float) player.getY(net.minecraft.client.Minecraft.getInstance().getFrameTime()) * 4.2F);
        rightArm.xRot = -2.45F + reach * 0.4F;
        leftArm.xRot = -2.45F - reach * 0.4F;
        rightArm.yRot = -0.32F;
        leftArm.yRot = 0.32F;
        rightArm.zRot = leftArm.zRot = 0;
        rightLeg.xRot = -0.45F + reach * 0.25F;
        leftLeg.xRot = -0.45F - reach * 0.25F;
        rightLeg.yRot = 0.12F;
        leftLeg.yRot = -0.12F;
        rightLeg.zRot = 0.06F;
        leftLeg.zRot = -0.06F;
    }
}
