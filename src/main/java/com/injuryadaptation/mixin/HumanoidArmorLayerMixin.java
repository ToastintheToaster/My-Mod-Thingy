package com.injuryadaptation.mixin;

import com.injuryadaptation.prosthetic.Prosthetics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Armor would otherwise float where a limb used to be. */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin {
    @Inject(method = "renderArmorPiece", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;setPartVisibility(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void injuryAdaptation$hideMissing(PoseStack pose, MultiBufferSource buffers, LivingEntity entity,
            EquipmentSlot slot, int light, HumanoidModel<?> model, CallbackInfo ci) {
        int legs = com.injuryadaptation.zombie.ZombieLegs.of(entity);
        if (legs != 0 && (slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET)) {
            if ((legs & com.injuryadaptation.zombie.ZombieLegs.LOST_RIGHT) != 0) model.rightLeg.visible = false;
            if ((legs & com.injuryadaptation.zombie.ZombieLegs.LOST_LEFT) != 0) model.leftLeg.visible = false;
        }
        if (!(entity instanceof Player player)) return;
        if (slot == EquipmentSlot.CHEST) {
            if (Prosthetics.isMissing(player, Limb.RIGHT_ARM)) model.rightArm.visible = false;
            if (Prosthetics.isMissing(player, Limb.LEFT_ARM)) model.leftArm.visible = false;
        } else if (slot == EquipmentSlot.LEGS) {
            if (Prosthetics.isMissing(player, Limb.RIGHT_LEG)) model.rightLeg.visible = false;
            if (Prosthetics.isMissing(player, Limb.LEFT_LEG)) model.leftLeg.visible = false;
        } else if (slot == EquipmentSlot.FEET) {
            if (Prosthetics.isMissing(player, Limb.RIGHT_FOOT)) model.rightLeg.visible = false;
            if (Prosthetics.isMissing(player, Limb.LEFT_FOOT)) model.leftLeg.visible = false;
        }
    }
}
