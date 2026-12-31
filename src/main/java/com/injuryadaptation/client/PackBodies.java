package com.injuryadaptation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.raiiiden.ragdollified.client.ClientModelSnapshots;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollRenderer;
import com.raiiiden.ragdollified.client.ModelPartTree;
import com.raiiiden.ragdollified.client.ModelSnapshot;
import com.raiiiden.ragdollified.client.compat.ETFCompatibilityHelper;
import com.raiiiden.ragdollified.client.compat.EmfCompat;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.slf4j.Logger;

/**
 * Resource pack mob models on Ragdollified's bodies, for packs such as Torturable Healthbars that show injuries as
 * extra layers of the model with textures of their own. Ragdollified draws the plain mob for those. Only loaded when
 * both Ragdollified and Entity Model Features are installed.
 */
public final class PackBodies {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MOST = 128;
    /** The pack may still change its mind about how bad it looks for this long after the fall. */
    private static final int SETTLING = 20;
    private static final int WATCHED = 400;

    /** A model as the pack had it, split into one copy of the whole for every texture used in it. */
    private static final class Body {
        final WeakReference<LivingEntity> entity;
        int age;
        @Nullable ResourceLocation texture;
        final Map<String, ModelPart> plain = new HashMap<>();
        final List<Layer> layers = new ArrayList<>();

        Body(LivingEntity entity) {
            this.entity = new WeakReference<>(entity);
        }
    }

    private record Layer(ResourceLocation texture, Map<String, ModelPart> parts) {}

    private record Placed(PoseStack pose, String part, int light, int overlay) {}

    private static final Map<Integer, Body> BODIES = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Body> eldest) {
            return size() > MOST;
        }
    };
    /** Which part of which vanilla model Ragdollified is drawing. */
    private static final Map<ModelPart, String> NAMES = new WeakHashMap<>();
    private static final List<Placed> PLACED = new ArrayList<>();
    private static final Nothing NOTHING = new Nothing();
    @Nullable private static Body drawing;
    @Nullable private static VertexConsumer skin;
    private static boolean posing;
    private static boolean broken;
    private static Field textureOverride;

    private PackBodies() {}

    /** Ragdollified is about to turn this mob into a ragdoll. */
    public static void remember(LivingEntity entity, Object model) {
        if (posing || broken || entity instanceof Player) return;
        Body old = BODIES.get(entity.getId());
        if (old != null && old.age < 3) return;
        BODIES.remove(entity.getId());
        if (EmfCompat.customRoot(model) == null) return;
        Body body = new Body(entity);
        if (copy(entity, body)) BODIES.put(entity.getId(), body);
    }

    private static boolean copy(LivingEntity entity, Body body) {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (textureOverride == null) {
                textureOverride = Class.forName("traben.entity_model_features.models.parts.EMFModelPart").getField("textureOverride");
            }
            if (!(mc.getEntityRenderDispatcher().getRenderer(entity) instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> renderer)) return false;
            // The pack's own animations decide what is torn off or charred, so let them run once without drawing anything.
            posing = true;
            try {
                mc.getEntityRenderDispatcher().render(entity, 0, 0, 0, entity.getYRot(), 1, new PoseStack(), type -> NOTHING, LightTexture.FULL_BRIGHT);
            } finally {
                posing = false;
            }
            ModelPart root = EmfCompat.customRoot(renderer.getModel());
            if (root == null) return false;
            ResourceLocation main = EmfCompat.modelTexture(root);
            int variant = EmfCompat.variant(root);
            Map<ModelPart, ResourceLocation> textures = new IdentityHashMap<>();
            sort(root, null, main, textures, 0);
            // Models made for a later Minecraft may name a texture that this one doesn't have.
            body.texture = main == null || mc.getResourceManager().getResource(main).isEmpty() ? null : ETFCompatibilityHelper.getVariantTexture(entity, main);
            body.plain.clear();
            body.plain.putAll(copyOf(root, variant, textures, null));
            body.layers.clear();
            for (ResourceLocation texture : textures.values().stream().filter(Objects::nonNull).distinct().toList()) {
                body.layers.add(new Layer(ETFCompatibilityHelper.getVariantTexture(entity, texture), copyOf(root, variant, textures, texture)));
            }
            return !body.plain.isEmpty();
        } catch (Exception | LinkageError e) {
            broken = true;
            LOGGER.warn("Resource pack mob models can't be copied onto ragdolls with this version of Entity Model Features", e);
            return false;
        }
    }

    /** Null stands for the mob's own texture. Parts without a texture use the one of the part they belong to. */
    private static void sort(ModelPart part, @Nullable ResourceLocation inherited, @Nullable ResourceLocation main,
            Map<ModelPart, ResourceLocation> textures, int depth) throws IllegalAccessException {
        if (depth > 16 || textures.containsKey(part)) return;
        ResourceLocation own = textureOverride.getDeclaringClass().isInstance(part) ? (ResourceLocation) textureOverride.get(part) : null;
        ResourceLocation texture = own == null ? inherited : own.equals(main) ? null : own;
        textures.put(part, texture);
        for (ModelPart child : ModelPartTree.childrenOf(part).values()) sort(child, texture, main, textures, depth + 1);
    }

    private static Map<String, ModelPart> copyOf(ModelPart root, int variant, Map<ModelPart, ResourceLocation> textures, @Nullable ResourceLocation texture) {
        ModelPart copy = ModelSnapshot.copy(root, part -> EmfCompat.isHidden(part, variant) || !Objects.equals(textures.get(part), texture),
                part -> EmfCompat.isCustomPart(part) ? part.storePose() : EmfCompat.packRest(part));
        Map<String, ModelPart> parts = new HashMap<>();
        if (copy != null) ModelPartTree.forEachNamed(copy, parts::putIfAbsent);
        return parts;
    }

    /** Ragdollified hides mobs that became ragdolls, which would also stop the drawing above. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        if (posing) event.setCanceled(false);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BODIES.isEmpty()) return;
        if (Minecraft.getInstance().level == null) {
            BODIES.clear();
            return;
        }
        for (Body body : BODIES.values()) {
            if (++body.age > WATCHED || body.age % (body.age <= SETTLING ? 3 : 10) != 0) continue;
            LivingEntity entity = body.entity.get();
            if (entity != null && !entity.isRemoved() && !broken) copy(entity, body);
        }
    }

    @Nullable
    private static Body of(ClientRagdoll ragdoll) {
        return broken || ragdoll.isPlayer() ? null : BODIES.get(ragdoll.getOriginalEntityId());
    }

    /** The pack's texture for the whole mob, if its model names one. */
    @Nullable
    public static ResourceLocation texture(ClientRagdoll ragdoll) {
        Body body = of(ragdoll);
        return body == null ? null : body.texture;
    }

    public static void begin(ClientRagdoll ragdoll, VertexConsumer consumer) {
        drawing = of(ragdoll);
        skin = consumer;
        PLACED.clear();
    }

    /** True if the pack's version of this part was drawn instead. */
    public static boolean draw(ModelPart part, PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        if (drawing == null || consumer != skin) return false;
        String name = nameOf(part);
        ModelPart replacement = name == null ? null : drawing.plain.get(name);
        if (replacement == null) return false;
        if (!part.visible) return true;
        pose.pushPose();
        // From where the vanilla part is now, back out of its usual place, and into the pack's.
        part.translateAndRotate(pose);
        PartPose rest = part.getInitialPose();
        pose.mulPose(new Quaternionf().rotationZYX(rest.zRot, rest.yRot, rest.xRot).conjugate());
        pose.translate(-rest.x / 16, -rest.y / 16, -rest.z / 16);
        replacement.render(pose, consumer, light, overlay);
        if (!drawing.layers.isEmpty()) {
            PoseStack saved = new PoseStack();
            saved.last().pose().set(pose.last().pose());
            saved.last().normal().set(pose.last().normal());
            PLACED.add(new Placed(saved, name, light, overlay));
        }
        pose.popPose();
        return true;
    }

    /** The other textures wait until here: asking for another texture ends the one being drawn. */
    public static void end(MultiBufferSource buffers) {
        Body body = drawing;
        drawing = null;
        skin = null;
        if (body != null) {
            for (Layer layer : body.layers) {
                VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(layer.texture));
                for (Placed placed : PLACED) {
                    ModelPart part = layer.parts.get(placed.part);
                    if (part != null) part.render(placed.pose, consumer, placed.light, placed.overlay);
                }
            }
        }
        PLACED.clear();
    }

    @Nullable
    private static String nameOf(ModelPart part) {
        if (NAMES.isEmpty()) findNames();
        return NAMES.get(part);
    }

    private static void findNames() {
        for (Field field : ClientRagdollRenderer.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) continue;
            boolean root = field.getType() == ModelPart.class;
            if (!root && !HumanoidModel.class.isAssignableFrom(field.getType()) && !HierarchicalModel.class.isAssignableFrom(field.getType())) continue;
            try {
                field.setAccessible(true);
                Object value = field.get(null);
                if (value instanceof HierarchicalModel<?> model) value = model.root();
                if (value instanceof ModelPart tree) {
                    ModelPartTree.forEachNamed(tree, (name, part) -> NAMES.putIfAbsent(part, name));
                } else if (value instanceof HumanoidModel<?> model) {
                    NAMES.put(model.head, "head");
                    NAMES.put(model.hat, "hat");
                    NAMES.put(model.body, "body");
                    NAMES.put(model.rightArm, "right_arm");
                    NAMES.put(model.leftArm, "left_arm");
                    NAMES.put(model.rightLeg, "right_leg");
                    NAMES.put(model.leftLeg, "left_leg");
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.debug("Skipped a ragdoll model", e);
            }
        }
    }

    /** For tests. */
    public static String describe(int entity) {
        Body body = BODIES.get(entity);
        return body == null ? "none" : body.texture + " " + body.plain.keySet() + " " + body.layers.stream().map(l -> l.texture.toString()).toList();
    }

    private static final class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {}

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {}

        @Override
        public void unsetDefaultColor() {}
    }
}
