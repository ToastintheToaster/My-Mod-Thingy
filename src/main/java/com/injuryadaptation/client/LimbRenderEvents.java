package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Registry;
import com.injuryadaptation.prosthetic.Prosthetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class LimbRenderEvents {
    // Runs after Prototype: Pain has set which limbs show.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (event.getEntity() instanceof AbstractClientPlayer player) {
            LimbRenderer.hideReplaced(player, event.getRenderer().getModel());
        }
    }

    /** First person: the bare arm. */
    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        LimbRenderer.Side side = event.getArm() == HumanoidArm.LEFT ? LimbRenderer.Side.LEFT_ARM : LimbRenderer.Side.RIGHT_ARM;
        if (!Prosthetics.isMissing(player, side.upper) && !Prosthetics.isMissing(player, side.end)) return;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);

        // Same neutral pose vanilla uses for the first-person arm.
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        model.attackTime = 0.0F;
        model.crouching = false;
        model.swimAmount = 0.0F;
        model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        side.part(model).xRot = 0.0F;
        LimbRenderer.draw(player, model, side, event.getPoseStack(), event.getMultiBufferSource(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
    }

    @Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
            for (var type : net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES) addZombieLayer(event, type);
            for (String skin : event.getSkins()) {
                LivingEntityRenderer<?, ?> found = event.getSkin(skin);
                if (found instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new WoundLayer(renderer));
                    renderer.addLayer(new LimbLayer(renderer));
                }
            }
        }

        @SubscribeEvent
        public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(Registry.HANGING_ROPE.get(), RopeRenderer::new);
            event.registerEntityRenderer(Registry.THROWN_ROPE.get(), ThrownItemRenderer::new);
        }

        @SubscribeEvent
        public static void onParticles(net.minecraftforge.client.event.RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(Registry.BLOOD_DROP.get(), BloodDrop.Provider::new);
        }

        /** Other mods' zombies too, as far as they are drawn with a humanoid model. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static void addZombieLayer(EntityRenderersEvent.AddLayers event, net.minecraft.world.entity.EntityType type) {
            try {
                net.minecraft.client.renderer.entity.EntityRenderer found = event.getRenderer(type);
                if (found instanceof LivingEntityRenderer renderer && !(renderer instanceof PlayerRenderer)
                        && renderer.getModel() instanceof net.minecraft.client.model.HumanoidModel) renderer.addLayer(new ZombieLook.Layer(renderer));
            } catch (RuntimeException e) {
                // Not a renderer for living things after all.
            }
        }

        private ModBus() {}
    }

    private LimbRenderEvents() {}
}
