package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.body.Bodies;
import com.injuryadaptation.mixin.pain.HealthScreenAccessor;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** The medical check key also works on the dead. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class BodyCheck {
    private static final double REACH = 3.2;
    private static long asked;

    private BodyCheck() {}

    /** The body the player looks at, or null. Bodies lie flat, so a near miss counts. */
    @Nullable
    static Entity lookedAt() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1).scale(REACH + 1));
        Entity nearest = null;
        double best = REACH * REACH;
        for (Entity entity : mc.level.getEntities(player, player.getBoundingBox().inflate(REACH + 1), e -> Bodies.owner(e) != null)) {
            double distance = entity.distanceToSqr(player);
            if (distance < best && entity.getBoundingBox().inflate(0.35).clip(eye, end).isPresent()) {
                best = distance;
                nearest = entity;
            }
        }
        return nearest;
    }

    // Prototype: Pain opens the player's own menu when it finds nobody else to look at.
    @SubscribeEvent
    public static void onOpen(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getNewScreen() == null || event.getNewScreen().getClass() != HealthScreen.class || event.getCurrentScreen() != null
                || mc.player == null || mc.player.isShiftKeyDown()
                || ((HealthScreenAccessor) event.getNewScreen()).injuryAdaptation$getTarget() != mc.player) return;
        Entity body = lookedAt();
        if (body == null) return;
        event.setCanceled(true);
        long now = net.minecraft.Util.getMillis();
        if (now - asked < 700) return;
        asked = now;
        Network.sendCheckBody(body.getId());
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && Bodies.owner(event.getEntity()) != null) WoundSkin.setBody(event.getEntity().getId(), null);
    }
}
