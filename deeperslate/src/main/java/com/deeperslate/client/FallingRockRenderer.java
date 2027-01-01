package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.FallingRock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class FallingRockRenderer extends EntityRenderer<FallingRock> {
    public FallingRockRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public void render(FallingRock rock, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(rock.look(), pose, buffer, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
        super.render(rock, yaw, partialTick, pose, buffer, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(FallingRock rock) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Registration {
        @SubscribeEvent
        static void onRegister(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(Deeperslate.FALLING_ROCK.get(), FallingRockRenderer::new);
            event.registerEntityRenderer(Deeperslate.REACHER.get(), ReacherRenderer::new);
            event.registerBlockEntityRenderer(Deeperslate.TRIPLINE_ENTITY.get(), context -> new TriplineRenderer());
            event.registerBlockEntityRenderer(Deeperslate.SWINGING_LOG_ENTITY.get(), context -> new SwingingLogRenderer());
        }

        @SubscribeEvent
        static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(ReacherRenderer.LAYER, ReacherRenderer::model);
        }
    }
}
