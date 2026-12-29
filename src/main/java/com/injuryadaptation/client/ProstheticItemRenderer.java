package com.injuryadaptation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Draws the item as the arm itself, so its look follows the wood used. */
public class ProstheticItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final IClientItemExtensions EXTENSION = new IClientItemExtensions() {
        private ProstheticItemRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new ProstheticItemRenderer();
            return renderer;
        }
    };

    private ProstheticItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0F, -6.0F / 16.0F, 0.0F);
        ProstheticModel.render(stack, ProstheticModel.Shape.ARM, pose, buffers, light, overlay);
        pose.popPose();
    }
}
