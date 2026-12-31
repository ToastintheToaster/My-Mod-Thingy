package com.injuryadaptation.mixin;

import com.injuryadaptation.client.WoundSkin;
import com.injuryadaptation.client.sound.SoundConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player's own arm in first person shows its wounds and bandages too. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void injuryAdaptation$wounds(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
            ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        ResourceLocation wounds = SoundConfig.SHOW_INJURIES.get() ? WoundSkin.of(player) : null;
        if (wounds == null) return;
        var out = buffers.getBuffer(RenderType.entityTranslucent(wounds));
        arm.render(pose, out, light, OverlayTexture.NO_OVERLAY);
        sleeve.render(pose, out, light, OverlayTexture.NO_OVERLAY);
    }
}
