package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.PackBodies;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.raiiiden.ragdollified.MobModelHelper;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resource pack models on limp and dead mobs, where Ragdollified would draw the plain mob. */
@Pseudo
@Mixin(value = ClientRagdollRenderer.class, remap = false)
public abstract class MobRagdollMixin {
    @Shadow
    private static ClientModelSnapshots.Snapshot usableSnapshot(ClientRagdoll ragdoll) {
        throw new AssertionError();
    }

    @Inject(method = "getBaseMobTexture", at = @At("RETURN"), cancellable = true)
    private static void injuryAdaptation$packTexture(ClientRagdoll ragdoll, CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation texture = PackBodies.texture(ragdoll);
        if (texture != null && usableSnapshot(ragdoll) == null) cir.setReturnValue(texture);
    }

    @Inject(method = "renderMobModel", at = @At("HEAD"))
    private static void injuryAdaptation$begin(ClientRagdoll ragdoll, MobModelHelper.ModelType type, String mob, ResourceLocation texture,
            PoseStack pose, MultiBufferSource buffers, VertexConsumer consumer, int light, RagdollTransform a, RagdollTransform b,
            RagdollTransform c, RagdollTransform d, RagdollTransform e, RagdollTransform f, @Coerce Object scale, CallbackInfoReturnable<Object> cir) {
        // Models that Ragdollified can use itself are left to it.
        if (usableSnapshot(ragdoll) == null) PackBodies.begin(ragdoll, consumer);
    }

    @Inject(method = "renderMobModel", at = @At("RETURN"))
    private static void injuryAdaptation$end(ClientRagdoll ragdoll, MobModelHelper.ModelType type, String mob, ResourceLocation texture,
            PoseStack pose, MultiBufferSource buffers, VertexConsumer consumer, int light, RagdollTransform a, RagdollTransform b,
            RagdollTransform c, RagdollTransform d, RagdollTransform e, RagdollTransform f, @Coerce Object scale, CallbackInfoReturnable<Object> cir) {
        PackBodies.end(buffers);
    }

    @Redirect(method = {"renderHumanoidPartPhysics*", "renderAnimalPart*", "renderAnimalPartScaledXYZ*", "renderAnimalPartRotated*", "renderPropPart*"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V", remap = true))
    private static void injuryAdaptation$draw(ModelPart part, PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        if (!PackBodies.draw(part, pose, consumer, light, overlay)) part.render(pose, consumer, light, overlay);
    }
}
