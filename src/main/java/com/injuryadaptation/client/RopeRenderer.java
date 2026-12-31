package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.rope.RopeBody;
import com.injuryadaptation.rope.RopeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws the rope as a thin square tube through its points, with a small iron hook at the top. */
public class RopeRenderer extends EntityRenderer<RopeEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/entity/rope.png");
    private static final float HALF = 0.045F;

    public RopeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RopeEntity rope, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        RopeBody body = rope.body;
        if (body.points() < 2) return;
        Vec3 origin = rope.getPosition(partialTick);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Vec3 last = body.at(0, partialTick);
        int lastLight = light(rope, last);
        for (int i = 1; i < body.points(); i++) {
            Vec3 next = body.at(i, partialTick);
            int nextLight = light(rope, next);
            tube(out, pose, last.subtract(origin), next.subtract(origin), HALF, (i - 1) % 2 * 0.5F, 0, lastLight, nextLight);
            last = next;
            lastLight = nextLight;
        }
        // The hook, and a knot at the end.
        Vec3 top = body.at(0, partialTick).subtract(origin);
        tube(out, pose, top.add(0, 0.1, 0), top.add(0, -0.14, 0), 0.075F, 0, 0.5F, light(rope, body.at(0, 1)), lastLight);
        Vec3 end = last.subtract(origin);
        tube(out, pose, end.add(0, 0.08, 0), end.add(0, -0.05, 0), 0.075F, 0, 0, lastLight, lastLight);
    }

    private static int light(RopeEntity rope, Vec3 at) {
        return LevelRenderer.getLightColor(rope.level(), BlockPos.containing(at));
    }

    private static void tube(VertexConsumer out, PoseStack pose, Vec3 from, Vec3 to, float half, float v, float u, int lightFrom, int lightTo) {
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() < 1.0E-7) return;
        Vec3 a = way.cross(Math.abs(way.y) > way.length() * 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(half);
        Vec3 b = way.cross(a).normalize().scale(half);
        Vec3[] corners = {a.add(b), a.subtract(b), a.scale(-1).subtract(b), b.subtract(a)};
        for (int i = 0; i < 4; i++) {
            Vec3 one = corners[i];
            Vec3 two = corners[(i + 1) % 4];
            Vec3 normal = one.add(two).normalize();
            float u0 = u + i * 0.125F % 0.5F;
            vertex(out, pose, from.add(one), u0, v, lightFrom, normal);
            vertex(out, pose, from.add(two), u0 + 0.125F, v, lightFrom, normal);
            vertex(out, pose, to.add(two), u0 + 0.125F, v + 0.5F, lightTo, normal);
            vertex(out, pose, to.add(one), u0, v + 0.5F, lightTo, normal);
        }
    }

    private static void vertex(VertexConsumer out, PoseStack pose, Vec3 at, float u, float v, int light, Vec3 normal) {
        var last = pose.last();
        out.vertex(last.pose(), (float) at.x, (float) at.y, (float) at.z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(last.normal(), (float) normal.x, Math.max(0.35F, (float) normal.y), (float) normal.z).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(RopeEntity rope) {
        return TEXTURE;
    }
}
