package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.WoundedBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientDetachedLimb;
import com.raiiiden.ragdollified.client.ClientRagdollRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Torn off parts are drawn once more, with their wounds. On its own, so that other versions of Ragdollified lose no more than this. */
@Pseudo
@Mixin(value = ClientRagdollRenderer.class, remap = false)
public abstract class TornLimbMixin {
    @Shadow
    private static void renderDetachedLimb(ClientDetachedLimb limb, RagdollTransform transform, PoseStack pose, MultiBufferSource buffers, int light, double distance) {
        throw new AssertionError();
    }

    @Inject(method = "renderDetachedLimb", at = @At("RETURN"))
    private static void injuryAdaptation$torn(ClientDetachedLimb limb, RagdollTransform transform, PoseStack pose, MultiBufferSource buffers, int light, double distance, CallbackInfo ci) {
        ResourceLocation skin = WoundedBodies.beginLoose(limb);
        if (skin == null) return;
        pose.pushPose();
        try {
            pose.translate(-transform.position.x, -transform.position.y, -transform.position.z);
            RenderType type = RenderType.entityTranslucent(skin);
            renderDetachedLimb(limb, transform, pose, any -> buffers.getBuffer(type), light, distance);
        } finally {
            pose.popPose();
            WoundedBodies.endLoose();
        }
    }
}
