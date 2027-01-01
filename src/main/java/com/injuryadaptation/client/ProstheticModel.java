package com.injuryadaptation.client;

import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.ProstheticTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;

/**
 * Prosthetic shapes, textured with the block they are made of. Limb space: x and z centred,
 * y 0 at the shoulder or hip and 12 at the tip, in pixels.
 */
public final class ProstheticModel {
    /** Real limb left above a missing hand or foot. */
    public static final int STUMP = 9;

    public enum Shape { ARM, HAND, LEG, FOOT }

    private static final Map<ProstheticTier, Map<Shape, ModelPart>> PARTS = new EnumMap<>(ProstheticTier.class);

    static {
        for (ProstheticTier tier : ProstheticTier.values()) {
            Map<Shape, ModelPart> shapes = new EnumMap<>(Shape.class);
            for (Shape shape : Shape.values()) shapes.put(shape, bake(c -> build(c, tier, shape)));
            PARTS.put(tier, shapes);
        }
    }

    // Each box must unfold inside a 16x16 texture: 2 * (width + depth) and height + depth up to 16.
    private static void build(CubeListBuilder c, ProstheticTier tier, Shape shape) {
        c.texOffs(0, 0);
        boolean whole = shape == Shape.ARM || shape == Shape.LEG;
        boolean leg = shape == Shape.LEG || shape == Shape.FOOT;
        switch (tier) {
            case WOOD -> {
                // A cup and a peg; the arm ends in a blunt paddle.
                c.addBox(-2, whole ? 0 : 8, -2, 4, whole ? 4 : 2, 4, new CubeDeformation(0.15F));
                float pegTop = whole ? 4 : 10;
                if (leg) {
                    c.addBox(-1, pegTop, -1, 2, 12 - pegTop, 2);
                } else {
                    if (whole) c.addBox(-1, 4, -1, 2, 5, 2);
                    c.addBox(-1.5F, 9.5F, -1.5F, 3, 2.5F, 3);
                }
            }
            case IRON -> {
                // Plated, with a visible joint and a two-pronged grip or flat foot.
                if (whole) {
                    c.addBox(-2, 0, -2, 4, 4, 4);
                    c.addBox(-1, 4, -1, 2, 2, 2);
                    c.addBox(-1.5F, 6, -1.5F, 3, 3, 3);
                }
                c.addBox(-2, 9, -2, 4, 1, 4, new CubeDeformation(0.1F));
                if (leg) {
                    c.addBox(-2, 10, -2, 4, 2, 4);
                    c.addBox(-2, 10.5F, -3.5F, 4, 1.5F, 2);
                } else {
                    c.addBox(-2, 10, -1.5F, 1, 2, 3);
                    c.addBox(1, 10, -1.5F, 1, 2, 3);
                }
            }
            case NETHERITE -> {
                // Full-sized limb with a slim joint, fingers and a proper foot.
                if (whole) {
                    c.addBox(-2, 0, -2, 4, 5, 4);
                    c.addBox(-1.5F, 5, -1.5F, 3, 1, 3);
                    c.addBox(-2, 6, -2, 4, 3, 4);
                }
                if (leg) {
                    c.addBox(-2, 9, -2, 4, 3, 4, new CubeDeformation(0.05F));
                    c.addBox(-2, 10, -4, 4, 2, 2);
                } else {
                    c.addBox(-2, 9, -2, 4, 1, 4, new CubeDeformation(0.05F));
                    for (int i = 0; i < 3; i++) c.addBox(-2 + i * 1.5F, 10, -2, 1, 2, 1);
                    c.addBox(-0.5F, 10, 1, 1, 1.5F, 1);
                }
            }
        }
    }

    static ModelPart bake(Consumer<CubeListBuilder> shape) {
        return bake(shape, 16);
    }

    static ModelPart bake(Consumer<CubeListBuilder> shape, int textureSize) {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder cubes = CubeListBuilder.create();
        shape.accept(cubes);
        mesh.getRoot().addOrReplaceChild("part", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, textureSize, textureSize).bakeRoot().getChild("part");
    }

    /** The game's own cracks from mining, from 0 to 9. */
    public static net.minecraft.resources.ResourceLocation crackTexture(int stage) {
        return new net.minecraft.resources.ResourceLocation("textures/block/destroy_stage_" + stage + ".png");
    }

    public static TextureAtlasSprite sprite(ItemStack stack) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper()
                .getParticleIcon(((ProstheticItem) stack.getItem()).material(stack).defaultBlockState());
    }

    public static void render(ItemStack stack, Shape shape, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer consumer = sprite(stack)
                .wrap(buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
        ModelPart part = PARTS.get(((ProstheticItem) stack.getItem()).tier()).get(shape);
        part.render(pose, consumer, light, overlay);
        int cracks = ProstheticItem.cracks(stack);
        if (cracks >= 0) part.render(pose, buffers.getBuffer(RenderType.entityTranslucent(crackTexture(cracks))), light, overlay);
    }

    private ProstheticModel() {}
}
