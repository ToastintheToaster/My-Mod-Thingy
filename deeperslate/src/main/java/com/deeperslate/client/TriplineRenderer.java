package com.deeperslate.client;

import com.deeperslate.trap.TriplineBlock;
import com.deeperslate.trap.TriplineEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;

/** The line itself: thin and dull, with a glint that wanders along it now and then. */
public class TriplineRenderer implements BlockEntityRenderer<TriplineEntity> {
    private static final float THICK = 0.009F;

    @Override
    public void render(TriplineEntity line, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (line.length() == 0 || line.getBlockState().getValue(TriplineBlock.LIT) || line.getLevel() == null) return;
        Direction facing = line.getBlockState().getValue(TriplineBlock.FACING);
        float end = line.length() + 0.5F;
        float glint = (line.getLevel().getGameTime() % 90 + partial) / 90 * (end + 4) - 2;
        pose.pushPose();
        pose.translate(0.5, TriplineEntity.HEIGHT, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        VertexConsumer consumer = buffers.getBuffer(RenderType.leash());
        Matrix4f matrix = pose.last().pose();
        int parts = line.length() * 6;
        for (int turn = 0; turn < 2; turn++) {
            float dx = turn == 0 ? THICK : 0;
            float dy = turn == 0 ? 0 : THICK;
            // One strip there and back, so that it stays a closed shape.
            for (int i = 0; i <= parts; i++) {
                float z = end * i / parts;
                float bright = 0.34F + 0.6F * Math.max(0, 1 - Math.abs(z - glint) * 1.6F);
                consumer.vertex(matrix, -dx, -dy, z).color(bright, bright, bright * 1.05F, 1).uv2(light).endVertex();
                consumer.vertex(matrix, dx, dy, z).color(bright, bright, bright * 1.05F, 1).uv2(light).endVertex();
            }
            if (turn == 0) {
                // Invisible step over to the other strip
                consumer.vertex(matrix, THICK, 0, end).color(0, 0, 0, 1).uv2(light).endVertex();
                consumer.vertex(matrix, 0, -THICK, 0).color(0, 0, 0, 1).uv2(light).endVertex();
            }
        }
        pose.popPose();
    }
}
