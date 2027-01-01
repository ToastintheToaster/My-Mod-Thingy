package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.WoundedBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientDetachedLimb;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollRenderer;
import java.util.List;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wounds stay on limp bodies. */
@Pseudo
@Mixin(value = ClientRagdollRenderer.class, remap = false)
public abstract class RagdollRendererMixin {
    @Shadow
    private static void renderDetachedLimb(ClientDetachedLimb limb, RagdollTransform transform, PoseStack pose, MultiBufferSource buffers, int light) {
        throw new AssertionError();
    }

    /** Torn off parts once more, with their wounds. */
    @Inject(method = "renderDetachedLimb", at = @At("RETURN"))
    private static void injuryAdaptation$torn(ClientDetachedLimb limb, RagdollTransform transform, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        ResourceLocation skin = WoundedBodies.beginLoose(limb);
        if (skin == null) return;
        pose.pushPose();
        try {
            pose.translate(-transform.position.x, -transform.position.y, -transform.position.z);
            RenderType type = RenderType.entityTranslucent(skin);
            renderDetachedLimb(limb, transform, pose, any -> buffers.getBuffer(type), light);
        } finally {
            pose.popPose();
            WoundedBodies.endLoose();
        }
    }

    @Inject(method = "renderPlayerRagdoll", at = @At("HEAD"))
    private static void injuryAdaptation$begin(ClientRagdoll ragdoll, @Coerce Object snapshot, PoseStack pose, MultiBufferSource buffers,
            int light, float partialTick, double distance, CallbackInfo ci) {
        WoundedBodies.beginRagdoll(ragdoll);
    }

    @Inject(method = "renderPlayerRagdoll", at = @At("RETURN"))
    private static void injuryAdaptation$end(ClientRagdoll ragdoll, @Coerce Object snapshot, PoseStack pose, MultiBufferSource buffers,
            int light, float partialTick, double distance, CallbackInfo ci) {
        WoundedBodies.end();
    }

    @Inject(method = "renderPlayerBody", at = @At("TAIL"))
    private static void injuryAdaptation$wounds(PoseStack pose, MultiBufferSource buffers, int light, double distance,
            RagdollTransform a, RagdollTransform b, RagdollTransform c, RagdollTransform d, RagdollTransform e, RagdollTransform f,
            ResourceLocation skin, boolean slim, ResourceLocation cape, ItemStack helmet, ItemStack chest, ItemStack legs, ItemStack boots,
            AbstractClientPlayer player, float value, Object blood, List<?> curios, CallbackInfo ci) {
        WoundedBodies.draw(pose, buffers, light, distance, new RagdollTransform[] {a, b, c, d, e, f}, slim, value);
    }
}
