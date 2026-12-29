package com.injuryadaptation.client;

import com.injuryadaptation.client.ProstheticModel.Shape;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.mojang.blaze3d.vertex.PoseStack;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;

/** Hides missing limbs and draws what replaces them: a shortened limb, a prosthetic, or both. */
public final class LimbRenderer {
    enum Side {
        RIGHT_ARM(Limb.RIGHT_ARM, Limb.RIGHT_HAND, PlayerModelPart.RIGHT_SLEEVE, 40, 16, 40, 32),
        LEFT_ARM(Limb.LEFT_ARM, Limb.LEFT_HAND, PlayerModelPart.LEFT_SLEEVE, 32, 48, 48, 48),
        RIGHT_LEG(Limb.RIGHT_LEG, Limb.RIGHT_FOOT, PlayerModelPart.RIGHT_PANTS_LEG, 0, 16, 0, 32),
        LEFT_LEG(Limb.LEFT_LEG, Limb.LEFT_FOOT, PlayerModelPart.LEFT_PANTS_LEG, 16, 48, 0, 48);

        final Limb upper;
        final Limb end;
        final PlayerModelPart overlay;
        final ModelPart stump;
        final ModelPart slimStump;
        final ModelPart overlayStump;
        final ModelPart slimOverlayStump;

        Side(Limb upper, Limb end, PlayerModelPart overlay, int u, int v, int overlayU, int overlayV) {
            this.upper = upper;
            this.end = end;
            this.overlay = overlay;
            stump = stump(u, v, 4, 0);
            slimStump = stump(u, v, 3, 0);
            overlayStump = stump(overlayU, overlayV, 4, 0.25F);
            slimOverlayStump = stump(overlayU, overlayV, 3, 0.25F);
        }

        private static ModelPart stump(int u, int v, int width, float grow) {
            return ProstheticModel.bake(c -> c.texOffs(u, v)
                    .addBox(-width / 2.0F, 0, -2, width, ProstheticModel.STUMP, 4, new CubeDeformation(grow)), 64);
        }

        boolean isArm() {
            return this == RIGHT_ARM || this == LEFT_ARM;
        }

        ModelPart part(PlayerModel<?> model) {
            return switch (this) {
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
            };
        }

        private ModelPart overlayPart(PlayerModel<?> model) {
            return switch (this) {
                case RIGHT_ARM -> model.rightSleeve;
                case LEFT_ARM -> model.leftSleeve;
                case RIGHT_LEG -> model.rightPants;
                case LEFT_LEG -> model.leftPants;
            };
        }
    }

    /** The model's own limbs are whole, so any damaged one is hidden and redrawn by {@link #draw}. */
    static void hideReplaced(AbstractClientPlayer player, PlayerModel<?> model) {
        for (Side side : Side.values()) {
            if (Prosthetics.isMissing(player, side.upper) || Prosthetics.isMissing(player, side.end)) {
                side.part(model).visible = false;
                side.overlayPart(model).visible = false;
            }
        }
    }

    /** Draws nothing if the limb is whole. The model must already be posed. */
    static void draw(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model, Side side, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        boolean upperMissing = Prosthetics.isMissing(player, side.upper);
        if (!upperMissing && !Prosthetics.isMissing(player, side.end)) return;
        boolean slim = "slim".equals(player.getModelName());

        pose.pushPose();
        side.part(model).translateAndRotate(pose);
        if (side.isArm()) {
            // Arms hang off-centre from their pivot; move to the middle of the shoulder's top.
            float outwards = slim ? 0.5F : 1.0F;
            pose.translate((side == Side.RIGHT_ARM ? -outwards : outwards) / 16.0F, -2.0F / 16.0F, 0.0F);
        }
        if (!upperMissing) {
            var skin = buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation()));
            boolean narrow = slim && side.isArm();
            (narrow ? side.slimStump : side.stump).render(pose, skin, light, overlay);
            if (player.isModelPartShown(side.overlay)) {
                (narrow ? side.slimOverlayStump : side.overlayStump).render(pose, skin, light, overlay);
            }
        }
        ItemStack prosthetic = Prosthetics.covering(player, side.end);
        if (!prosthetic.isEmpty()) {
            Shape shape = side.isArm()
                    ? (upperMissing ? Shape.ARM : Shape.HAND)
                    : (upperMissing ? Shape.LEG : Shape.FOOT);
            if (slim && side.isArm()) pose.scale(0.8F, 1.0F, 1.0F);
            ProstheticModel.render(prosthetic, shape, pose, buffers, light, overlay);
        }
        pose.popPose();
    }

    private LimbRenderer() {}
}
