package com.deeperslate.mixin;

import com.deeperslate.monster.Reacher;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On their back, feet under the Reacher, instead of swimming. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V", at = @At("HEAD"), cancellable = true)
    private void deeperslate$pinned(AbstractClientPlayer player, PoseStack pose, float age, float yaw, float partial, CallbackInfo ci) {
        if (!(player.getVehicle() instanceof Reacher reacher) || !reacher.isMauling()) return;
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        // The player's place is where the head lies.
        pose.translate(0, 0.16, -1.55);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        ci.cancel();
    }
}
