package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/** Wounds, blood and bandages on the body. Armour covers them. */
public class WoundLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public WoundLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
            float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (player.isInvisible() || player.isSpectator() || !SoundConfig.SHOW_INJURIES.get()) return;
        ResourceLocation wounds = WoundSkin.of(player);
        if (wounds == null) return;
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(wounds)), light,
                LivingEntityRenderer.getOverlayCoords(player, 0), 1, 1, 1, 1);
    }
}
