package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.monster.Carcass;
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
    private final ModelPart head;
    private final ModelPart leftJaw;
    private final ModelPart rightJaw;
    private final ModelPart upper;
    private final ModelPart lower;
    private final ModelPart claw;

    public ReacherRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(LAYER);
        body = root.getChild("body");
        neck = root.getChild("neck");
        head = root.getChild("head");
        leftJaw = head.getChild("left_jaw");
        rightJaw = head.getChild("right_jaw");
        upper = root.getChild("upper");
        lower = root.getChild("lower");
        claw = root.getChild("claw");
        shadowRadius = 0.9F;
    }

    /** Looks along +z, up is +y, unlike Minecraft's own models. */
    public static LayerDefinition model() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                // Chest, waist and hips, with a spine and ribs on top
                .texOffs(0, 0).addBox(-4, -3.5F, 0, 8, 7, 9)
                .texOffs(0, 16).addBox(-2.5F, -2, -6, 5, 4, 6)
                .texOffs(0, 26).addBox(-3.5F, -2.5F, -12, 7, 5, 6)
                .texOffs(34, 0).addBox(-0.5F, 3.5F, 1, 1, 2, 2).texOffs(34, 0).addBox(-0.5F, 3.5F, 5, 1, 2, 2)
                .texOffs(34, 0).addBox(-0.5F, 2, -3, 1, 2, 2).texOffs(34, 0).addBox(-0.5F, 2.5F, -10, 1, 2, 2)
                .texOffs(40, 0).addBox(-4.5F, -4, 1.5F, 9, 8, 1).texOffs(40, 0).addBox(-4.5F, -4, 4, 9, 8, 1).texOffs(40, 0).addBox(-4.5F, -4, 6.5F, 9, 8, 1), PartPose.ZERO);
        // One block long, stretched to where the head is
        root.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 38).addBox(-1.5F, -1.5F, 0, 3, 3, 16), PartPose.ZERO);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(16, 38).addBox(-3, -0.5F, -1, 6, 4, 6), PartPose.ZERO);
        // No eyes. The face opens to both sides.
        head.addOrReplaceChild("left_jaw", CubeListBuilder.create().texOffs(40, 38).addBox(0, -3.5F, 0, 3, 5, 7)
                .texOffs(34, 0).addBox(-1, -3.2F, 1.5F, 1, 1, 1).texOffs(34, 0).addBox(-1.4F, -1.2F, 3.5F, 2, 1, 1).texOffs(34, 0).addBox(-1.4F, -3, 5.6F, 2, 1, 1).texOffs(34, 0).addBox(-1.2F, 0.2F, 5.8F, 2, 1, 1), PartPose.ZERO);
        head.addOrReplaceChild("right_jaw", CubeListBuilder.create().texOffs(40, 50).addBox(-3, -3.5F, 0, 3, 5, 7)
                .texOffs(34, 0).addBox(0, -0.4F, 1.5F, 1, 1, 1).texOffs(34, 0).addBox(-0.6F, -2.4F, 3.5F, 2, 1, 1).texOffs(34, 0).addBox(-0.6F, -1.6F, 5.6F, 2, 1, 1).texOffs(34, 0).addBox(-0.8F, -3.4F, 5.8F, 2, 1, 1), PartPose.ZERO);
        root.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 46).addBox(-1.25F, -1.25F, 0, 2.5F, 2.5F, 16), PartPose.ZERO);
        root.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(20, 46).addBox(-0.8F, -0.8F, 0, 1.6F, 1.6F, 16)
                .texOffs(0, 46).addBox(-1.4F, -1.4F, -1.2F, 2.8F, 2.8F, 2.4F), PartPose.ZERO);
        root.addOrReplaceChild("claw", CubeListBuilder.create().texOffs(34, 6).addBox(-2, -0.5F, -0.5F, 4, 1, 1).texOffs(34, 6).addBox(-0.5F, -0.5F, -2, 1, 1, 4), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(Reacher reacher, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(reacher.hurtTime > 0 || reacher.deathTime > 0 && reacher.deathTime < 12));
        Legs legs = reacher.legs();
        Vec3 here = reacher.getPosition(partial);
        float time = reacher.tickCount + partial;
        if (reacher.carcass != null) {
            dead(reacher, reacher.carcass, here, partial, pose, skin, light, overlay);
            super.render(reacher, yaw, partial, pose, buffers, light);
            return;
        }
        Vec3 up = legs.oldUp.lerp(legs.up, partial).normalize();
        float turn = Mth.rotLerp(partial, reacher.yBodyRotO, reacher.yBodyRot);
        float sag = Mth.lerp(partial, legs.oldSag, legs.sag);
        // Breathing, and trembling while it gets ready to grab
        double heave = 0.62 + 0.035 * Mth.sin(time * 0.11F) - 0.3 * sag;
        if (reacher.isReaching()) heave += 0.02 * Mth.sin(time * 2.1F);
        Vec3 centre = new Vec3(0, heave, 0);
        Quaternionf standing = Legs.frame(up, turn, Mth.lerp(partial, legs.oldRear, legs.rear)).rotateZ(0.35F * sag * Mth.sin(time * 0.8F));
        float gape = reacher.attack() == Reacher.Attack.CHEW && reacher.isHolding() ? 0.35F + 0.95F * reacher.work() * (1 - reacher.jolt)
                : reacher.isHolding() ? 0.5F + 0.25F * Mth.sin(time * 0.35F) + 0.4F * reacher.jolt
                : reacher.isReaching() || reacher.isCharging() ? Math.min(0.9F, reacher.reachingFor() * 0.1F) : 0.07F + 0.05F * Mth.sin(time * 0.19F) + 0.5F * sag;
        body(pose, skin, centre, standing, light, overlay);
        head(pose, skin, centre.add(Legs.neck(standing)), legs.oldHead.lerp(legs.head, partial).subtract(here), legs.oldLook.lerp(legs.look, partial), gape, light, overlay);

        for (int i = 0; i < Legs.COUNT; i++) {
            Legs.Leg leg = legs.legs[i];
            Vector3f joint = standing.transform(Legs.hip(i).toVector3f());
            Vec3 hip = centre.add(joint.x, joint.y, joint.z);
            Vec3 foot = leg.oldFoot.lerp(leg.foot, partial).subtract(here);
            double reach = foot.distanceTo(hip);
            double longest = Legs.UPPER + Legs.LOWER - 0.02;
            if (reach > longest) foot = hip.add(foot.subtract(hip).scale(longest / reach));
            Vec3 bend = leg.away.scale(1.0).add(up.scale(0.6)).add(new Vec3(joint.x, 0, joint.z).scale(0.9));
            leg(pose, skin, hip, Legs.knee(hip, foot, bend), foot, leg.away, light, overlay);
        }
        super.render(reacher, yaw, partial, pose, buffers, light);
    }

    private void dead(Reacher reacher, Carcass carcass, Vec3 here, float partial, PoseStack pose, VertexConsumer skin, int light, int overlay) {
        Vec3 centre = carcass.centre(partial).subtract(here);
        Quaternionf frame = carcass.frame(partial);
        body(pose, skin, centre, frame, light, overlay);
        Vec3 neckAt = centre.add(Legs.neck(frame));
        Vec3 headAt = carcass.head(partial).subtract(here);
        head(pose, skin, neckAt, headAt, headAt.subtract(neckAt).add(new Vec3(frame.transform(new Vector3f(0, 0, 0.3F)))), 0.5F, light, overlay);
        for (int i = 0; i < Legs.COUNT; i++) {
            leg(pose, skin, carcass.joint(i, partial).subtract(here), carcass.knee(i, partial).subtract(here), carcass.foot(i, partial).subtract(here), new Vec3(0, 1, 0), light, overlay);
        }
    }

    private void body(PoseStack pose, VertexConsumer skin, Vec3 centre, Quaternionf frame, int light, int overlay) {
        pose.pushPose();
        pose.translate(centre.x, centre.y, centre.z);
        pose.mulPose(frame);
        body.render(pose, skin, light, overlay);
        pose.popPose();
    }

    private void head(PoseStack pose, VertexConsumer skin, Vec3 from, Vec3 at, Vec3 look, float gape, int light, int overlay) {
        segment(pose, skin, neck, from, at, light, overlay);
        Vec3 way = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.asin(Mth.clamp(way.y, -1, 1))));
        leftJaw.yRot = gape;
        rightJaw.yRot = -gape;
        head.render(pose, skin, light, overlay);
        pose.popPose();
    }

    private void leg(PoseStack pose, VertexConsumer skin, Vec3 hip, Vec3 knee, Vec3 foot, Vec3 away, int light, int overlay) {
        segment(pose, skin, upper, hip, knee, light, overlay);
        segment(pose, skin, lower, knee, foot, light, overlay);
        pose.pushPose();
        pose.translate(foot.x, foot.y, foot.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) away.x, (float) (away.lengthSqr() < 0.1 ? 1 : away.y), (float) away.z));
        claw.render(pose, skin, light, overlay);
        pose.popPose();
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
