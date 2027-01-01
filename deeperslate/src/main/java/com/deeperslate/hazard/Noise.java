package com.deeperslate.hazard;

import com.deeperslate.Deeperslate;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** How far players really moved in the last tick, which the server doesn't keep by itself. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Noise {
    private static final Map<Player, double[]> MOVED = new WeakHashMap<>();

    private Noise() {}

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        Player player = event.player;
        double[] last = MOVED.computeIfAbsent(player, p -> new double[] {p.getX(), p.getZ(), 0});
        // Packets don't arrive evenly, so this is smoothed a little.
        last[2] = last[2] * 0.6 + Math.hypot(player.getX() - last[0], player.getZ() - last[1]) * 0.4;
        last[0] = player.getX();
        last[1] = player.getZ();
    }

    public static boolean isMoving(LivingEntity entity) {
        double[] moved = entity instanceof Player ? MOVED.get(entity) : null;
        return moved == null ? entity.getDeltaMovement().horizontalDistanceSqr() > 0.0004 : moved[2] > 0.02;
    }

    public static boolean isRunning(LivingEntity entity) {
        return entity.isSprinting() && isMoving(entity);
    }
}
