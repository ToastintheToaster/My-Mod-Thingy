package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.zombie.ZombieLegs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;

/** Bloody, dragging and missing legs on zombies, and the ones that crawl. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class ZombieLook {
    private static final ResourceLocation BLOOD = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/entity/leg_blood.png");
    private static final ResourceLocation STUMP = new ResourceLocation(InjuryAdaptation.MOD_ID, "textures/entity/stump.png");
    private static final ModelPart CUT = ProstheticModel.bake(c -> c.texOffs(0, 0).addBox(-1.9F, 0, -1.9F, 3.8F, 1.3F, 3.8F), 16);
    private static boolean lying;
    /** Entity Model Features' animation, or null. */
    private static Method animate;

    private ZombieLook() {}

    /**
     * Resource pack models move themselves while they are drawn, after everything here. For crawlers they are told to hold
     * still then, and made to move earlier instead, so that the arms can be put right afterwards.
     */
    static void findPackModels() {
        if (!ModList.get().isLoaded("entity_model_features")) return;
        try {
            Class<?> api = Class.forName("traben.entity_model_features.EMFAnimationApi");
            Class<?> entity = Class.forName("traben.entity_model_features.utils.EMFEntity");
            Method pause = api.getMethod("registerPauseCondition", Function.class);
            Method now = api.getMethod("animateModelForEntity", entity, EntityModel.class, boolean.class);
            Function<Object, Boolean> crawls = any -> any instanceof Zombie zombie && ZombieLegs.isCrawling(zombie);
            pause.invoke(null, crawls);
            animate = now;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().warn("Crawling zombies keep their resource pack's own pose with this version of Entity Model Features", e);
        }
    }

    // Last, so that nobody cancels it after this.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (ZombieLegs.of(entity) == 0 || !(event.getRenderer().getModel() instanceof HumanoidModel<?>)) return;
        if (!ZombieLegs.isCrawling(entity)) return;
        lying = true;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float yaw = (float) Math.toRadians(Mth.rotLerp(event.getPartialTick(), entity.yBodyRotO, entity.yBodyRot));
        float x = -Mth.sin(yaw);
        float z = Mth.cos(yaw);
        // Face down, with the middle of what is left of the body where the zombie is
        pose.translate(-x * 1.25F, 0.2F, -z * 1.25F);
        pose.mulPose(new Quaternionf().rotationAxis((float) Math.toRadians(84), z, 0, -x));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRendered(RenderLivingEvent.Post<?, ?> event) {
        if (ZombieLegs.of(event.getEntity()) == 0 || !(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) return;
        model.rightLeg.visible = model.leftLeg.visible = true;
        if (lying && ZombieLegs.isCrawling(event.getEntity())) event.getPoseStack().popPose();
        lying = false;
    }

    /** Called after the model has been posed for this zombie. */
    public static void pose(LivingEntity entity, EntityModel<?> any, float partial) {
        int legs = ZombieLegs.of(entity);
        if (legs == 0 || !(any instanceof HumanoidModel<?> model)) return;
        boolean crawls = ZombieLegs.isCrawling(entity);
        if (crawls) {
            if (animate != null) {
                try {
                    animate.invoke(null, entity, any, true);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    animate = null;
                }
            }
            // One arm after the other, pulling the rest along
            float pull = entity.walkAnimation.position(partial) * 1.5F;
            float far = 0.25F + 0.5F * Math.min(1, entity.walkAnimation.speed(partial) * 3);
            model.rightArm.xRot = -2.75F + Mth.sin(pull) * far;
            model.leftArm.xRot = -2.75F - Mth.sin(pull) * far;
            model.rightArm.yRot = model.leftArm.yRot = 0;
            model.rightArm.zRot = 0.18F + Mth.cos(pull) * 0.12F;
            model.leftArm.zRot = -0.18F + Mth.cos(pull) * 0.12F;
            if (entity.attackAnim > 0) model.rightArm.xRot += Mth.sin(entity.getAttackAnim(partial) * Mth.PI) * 1.3F;
            model.head.xRot = -1.25F;
            model.hat.copyFrom(model.head);
            model.body.yRot = Mth.cos(pull) * 0.07F;
        } else {
            drag(model.rightLeg, model.leftLeg, (legs & ZombieLegs.LIMPS_RIGHT) != 0);
            drag(model.leftLeg, model.rightLeg, (legs & ZombieLegs.LIMPS_LEFT) != 0);
        }
        model.rightLeg.visible = (legs & ZombieLegs.LOST_RIGHT) == 0;
        model.leftLeg.visible = (legs & ZombieLegs.LOST_LEFT) == 0;
    }

    /** The bad leg trails behind and hardly swings. */
    private static void drag(ModelPart bad, ModelPart good, boolean limps) {
        if (!limps) return;
        bad.xRot = bad.xRot * 0.25F + 0.18F + Math.max(0, -good.xRot) * 0.35F;
        bad.zRot += bad.x < 0 ? 0.1F : -0.1F;
        bad.yRot += bad.x < 0 ? 0.45F : -0.45F;
    }

    /** Added to everything with arms and legs; only zombies use it. */
    static final class Layer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            int legs = ZombieLegs.of(entity);
            if (legs == 0 || entity.isInvisible()) return;
            M model = getParentModel();
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0);
            if ((legs & (ZombieLegs.LIMPS_LEFT | ZombieLegs.LIMPS_RIGHT)) != 0) {
                VertexConsumer blood = buffers.getBuffer(RenderType.entityTranslucent(BLOOD));
                if ((legs & ZombieLegs.LIMPS_RIGHT) != 0) model.rightLeg.render(pose, blood, light, overlay);
                if ((legs & ZombieLegs.LIMPS_LEFT) != 0) model.leftLeg.render(pose, blood, light, overlay);
            }
            if ((legs & ZombieLegs.LOST_BOTH) != 0) {
                VertexConsumer flesh = buffers.getBuffer(RenderType.entityCutoutNoCull(STUMP));
                if ((legs & ZombieLegs.LOST_RIGHT) != 0) cut(pose, model.rightLeg, flesh, light, overlay);
                if ((legs & ZombieLegs.LOST_LEFT) != 0) cut(pose, model.leftLeg, flesh, light, overlay);
            }
        }

        private static void cut(PoseStack pose, ModelPart leg, VertexConsumer flesh, int light, int overlay) {
            pose.pushPose();
            pose.translate(leg.x / 16, leg.y / 16, leg.z / 16);
            CUT.render(pose, flesh, light, overlay);
            pose.popPose();
        }
    }
}
