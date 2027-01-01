package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.monster.Legs;
import com.deeperslate.monster.Reacher;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws the Reacher from where its feet really are: the body leans with them, and each leg is bent to fit between hip and foot. */
public class ReacherRenderer extends EntityRenderer<Reacher> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation(Deeperslate.ID, "reacher"), "main");
    private static final ResourceLocation TEXTURE = new ResourceLocation(Deeperslate.ID, "textures/entity/reacher.png");
    /** The leg parts are modelled one block long and stretched. */
    private static final float MODEL_LENGTH = 1;

    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart leftJaw;
    private final ModelPart rightJaw;
    private final ModelPart upper;
    private final ModelPart lower;
    private final ModelPart claw;

    public ReacherRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(LAYER);
        body = root.getChild("body");
        neck = body.getChild("neck");
        leftJaw = neck.getChild("left_jaw");
        rightJaw = neck.getChild("right_jaw");
        upper = root.getChild("upper");
        lower = root.getChild("lower");
        claw = root.getChild("claw");
        shadowRadius = 0.9F;
    }

    /** Looks along +z, up is +y, unlike Minecraft's own models. */
    public static LayerDefinition model() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                // Chest, waist and hips, with a spine and ribs on top
                .texOffs(0, 0).addBox(-4, -3.5F, 0, 8, 7, 9)
                .texOffs(0, 16).addBox(-2.5F, -2, -6, 5, 4, 6)
                .texOffs(0, 26).addBox(-3.5F, -2.5F, -12, 7, 5, 6)
                .texOffs(34, 0).addBox(-0.5F, 3.5F, 1, 1, 2, 2).texOffs(34, 0).addBox(-0.5F, 3.5F, 5, 1, 2, 2)
                .texOffs(34, 0).addBox(-0.5F, 2, -3, 1, 2, 2).texOffs(34, 0).addBox(-0.5F, 2.5F, -10, 1, 2, 2)
                .texOffs(40, 0).addBox(-4.5F, -4, 1.5F, 9, 8, 1).texOffs(40, 0).addBox(-4.5F, -4, 4, 9, 8, 1).texOffs(40, 0).addBox(-4.5F, -4, 6.5F, 9, 8, 1), PartPose.ZERO);
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(0, 38).addBox(-1.5F, -1.5F, 0, 3, 3, 5)
                .texOffs(16, 38).addBox(-3, 0.5F, 4, 6, 4, 6), PartPose.offset(0, 1, 8.5F));
        // No eyes. The face opens to both sides.
        neck.addOrReplaceChild("left_jaw", CubeListBuilder.create().texOffs(40, 38).addBox(0, -3.5F, 0, 3, 5, 7), PartPose.offset(0, 0.5F, 4));
        neck.addOrReplaceChild("right_jaw", CubeListBuilder.create().texOffs(40, 50).addBox(-3, -3.5F, 0, 3, 5, 7), PartPose.offset(0, 0.5F, 4));
        root.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 46).addBox(-1.25F, -1.25F, 0, 2.5F, 2.5F, 16), PartPose.ZERO);
        root.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(20, 46).addBox(-0.8F, -0.8F, 0, 1.6F, 1.6F, 16)
                .texOffs(0, 46).addBox(-1.4F, -1.4F, -1.2F, 2.8F, 2.8F, 2.4F), PartPose.ZERO);
        root.addOrReplaceChild("claw", CubeListBuilder.create().texOffs(34, 6).addBox(-2, -0.5F, -0.5F, 4, 1, 1).texOffs(34, 6).addBox(-0.5F, -0.5F, -2, 1, 1, 4), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(Reacher reacher, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(reacher.hurtTime > 0 || reacher.deathTime > 0));
        Legs legs = reacher.legs();
        Vec3 here = reacher.getPosition(partial);
        float time = reacher.tickCount + partial;
        float death = reacher.deathTime > 0 ? Math.min(1, (reacher.deathTime + partial) / 18) : 0;
        Vec3 up = legs.oldUp.lerp(legs.up, partial).normalize();
        float turn = Mth.rotLerp(partial, reacher.yBodyRotO, reacher.yBodyRot);
        // Breathing, and trembling while it gets ready to grab
        double heave = 0.62 + 0.035 * Mth.sin(time * 0.11F) - 0.5 * death;
        if (reacher.isReaching()) heave += 0.02 * Mth.sin(time * 2.1F);
        Vec3 centre = new Vec3(0, heave, 0);
        Quaternionf standing = new Quaternionf().rotationTo(0, 1, 0, (float) up.x, (float) up.y, (float) up.z).rotateY((float) Math.toRadians(-turn));

        pose.pushPose();
        pose.translate(centre.x, centre.y, centre.z);
        pose.mulPose(standing);
        float gape = reacher.isHolding() ? 0.75F : reacher.isReaching() ? Math.min(0.9F, reacher.reachingFor() * 0.1F) : 0.07F + 0.05F * Mth.sin(time * 0.19F);
        neck.xRot = 0.15F * Mth.sin(time * 0.07F);
        neck.yRot = reacher.isHunting() ? 0 : 0.5F * Mth.sin(time * 0.045F) * Mth.sin(time * 0.013F);
        leftJaw.yRot = gape;
        rightJaw.yRot = -gape;
        body.render(pose, skin, light, overlay);
        pose.popPose();

        for (int i = 0; i < Legs.COUNT; i++) {
            Legs.Leg leg = legs.legs[i];
            Vector3f joint = standing.transform(Legs.hip(i).toVector3f());
            Vec3 hip = centre.add(joint.x, joint.y, joint.z);
            Vec3 foot = leg.oldFoot.lerp(leg.foot, partial).subtract(here);
            // Dying, the legs fold in.
            if (death > 0) foot = foot.lerp(hip.add(joint.x * 2.2, 0.35, joint.z * 2.2), death * 0.8);
            double reach = foot.distanceTo(hip);
            double longest = Legs.UPPER + Legs.LOWER - 0.02;
            if (reach > longest) foot = hip.add(foot.subtract(hip).scale(longest / reach));
            Vec3 bend = leg.away.scale(1.0).add(up.scale(0.6)).add(new Vec3(joint.x, 0, joint.z).scale(0.9));
            Vec3 knee = Legs.knee(hip, foot, bend);
            segment(pose, skin, upper, hip, knee, light, overlay);
            segment(pose, skin, lower, knee, foot, light, overlay);
            pose.pushPose();
            pose.translate(foot.x, foot.y, foot.z);
            pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) leg.away.x, (float) Math.max(leg.away.y, leg.away.lengthSqr() < 0.1 ? 1 : leg.away.y), (float) leg.away.z));
            claw.render(pose, skin, light, overlay);
            pose.popPose();
        }
        super.render(reacher, yaw, partial, pose, buffers, light);
    }

    private static void segment(PoseStack pose, VertexConsumer skin, ModelPart part, Vec3 from, Vec3 to, int light, int overlay) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 0.01) return;
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.asin(Mth.clamp(way.y / length, -1, 1))));
        pose.scale(1, 1, (float) (length / MODEL_LENGTH));
        part.render(pose, skin, light, overlay);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Reacher reacher) {
        return TEXTURE;
    }
}
