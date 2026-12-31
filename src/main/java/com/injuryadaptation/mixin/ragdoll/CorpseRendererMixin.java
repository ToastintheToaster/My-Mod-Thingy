package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.WoundedBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raiiiden.ragdollifiedpc.client.CorpseRenderer;
import com.raiiiden.ragdollifiedpc.entity.CorpseEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** And on the corpses they become. Also under the name the method has outside the workshop. */
@Pseudo
@Mixin(value = CorpseRenderer.class, remap = false)
public abstract class CorpseRendererMixin {
    private static final String PLAIN = "render(Lcom/raiiiden/ragdollifiedpc/entity/CorpseEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    private static final String OUTSIDE = "m_7392_(Lcom/raiiiden/ragdollifiedpc/entity/CorpseEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = {PLAIN, OUTSIDE}, at = @At("HEAD"))
    private void injuryAdaptation$begin(CorpseEntity corpse, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        WoundedBodies.beginCorpse(corpse.getId());
    }

    @Inject(method = {PLAIN, OUTSIDE}, at = @At("RETURN"))
    private void injuryAdaptation$end(CorpseEntity corpse, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        WoundedBodies.end();
    }
}
