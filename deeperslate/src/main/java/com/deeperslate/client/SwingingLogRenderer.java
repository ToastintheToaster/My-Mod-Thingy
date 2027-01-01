package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.SpikeBlock;
import com.deeperslate.trap.SwingingLogBlock;
import com.deeperslate.trap.SwingingLogEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraftforge.client.model.data.ModelData;

/** The log, its spikes and its two chains, wherever the swing has taken them. */
public class SwingingLogRenderer implements BlockEntityRenderer<SwingingLogEntity> {
    private static final BlockState LOG = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();
    private static final float SIZE = 0.84F;
    private static final float SPIKE = 0.55F;

    @Override
    public void render(SwingingLogEntity trap, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = trap.getLevel();
        if (level == null) return;
        Direction facing = trap.getBlockState().getValue(SwingingLogBlock.FACING);
        int logLight = LevelRenderer.getLightColor(level, BlockPos.containing(trap.log(partial)));
        pose.pushPose();
        pose.translate(0.5, 0.6, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.mulPose(Axis.XP.rotation((float) -trap.angle(partial)));
        float length = (float) trap.length();
        // Chains to both ends
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 0.12, 0, 0);
            pose.mulPose(Axis.ZP.rotation((float) Math.atan2(side * 0.85, length - 0.3)));
            float chain = (float) Math.hypot(0.85, length - 0.3);
            for (float done = 0; done < chain; done += 1) {
                pose.pushPose();
                pose.translate(-0.5, -done - Math.min(1, chain - done), -0.5);
                pose.scale(1, Math.min(1, chain - done), 1);
                block(CHAIN, pose, buffers, logLight);
                pose.popPose();
            }
            pose.popPose();
        }
        pose.translate(0, -length, 0);
        for (int i = -1; i <= 1; i++) {
            pose.pushPose();
            pose.scale(1.15F, SIZE, SIZE);
            pose.translate(i * SIZE - 0.5, -0.5, -0.5);
            block(LOG, pose, buffers, logLight);
            pose.popPose();
        }
        // Spikes to the front and back
        BlockState spike = Deeperslate.SPIKE.get().defaultBlockState().setValue(SpikeBlock.THICKNESS, DripstoneThickness.TIP);
        for (int way = -1; way <= 1; way += 2) {
            for (int i = -1; i <= 1; i++) {
                pose.pushPose();
                pose.translate(i * 0.9, 0, way * (SIZE / 2 - 0.03));
                pose.mulPose(Axis.XP.rotationDegrees(way * 90));
                pose.scale(SPIKE, SPIKE, SPIKE);
                pose.translate(-0.5, 0, -0.5);
                block(spike, pose, buffers, logLight);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static void block(BlockState state, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    @Override
    public boolean shouldRenderOffScreen(SwingingLogEntity trap) {
        return true;
    }
}
