package com.deeperslate.client;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import com.deeperslate.hazard.CaveIns;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The ground trembling: barely at first, worse through the warning, hard during the cave-in itself. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT)
public final class Shaking {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int FADE = 40;
    private static float strength;
    private static int length;
    private static int age = -1;
    private static float pitch;
    private static float roll;
    private static float oldPitch;
    private static float oldRoll;

    private Shaking() {}

    public static void start(float newStrength, int ticks) {
        strength = newStrength;
        length = ticks;
        age = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        oldPitch = pitch;
        oldRoll = roll;
        float now = 0;
        if (age >= 0 && mc.level != null && ++age < length) {
            float level = age < CaveIns.WARNING ? 0.04F + 0.26F * Mth.square(age / (float) CaveIns.WARNING)
                    : Math.min(1, 0.3F + (age - CaveIns.WARNING) / 30.0F);
            now = strength * Math.min(level, (length - age) / (float) FADE) * Config.SHAKE.get().floatValue();
        } else {
            age = -1;
        }
        pitch = (RANDOM.nextFloat() * 2 - 1) * 1.6F * now;
        roll = (RANDOM.nextFloat() * 2 - 1) * 2.2F * now;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (age < 0 && oldPitch == 0) return;
        float part = (float) event.getPartialTick();
        event.setPitch(event.getPitch() + Mth.lerp(part, oldPitch, pitch));
        event.setRoll(event.getRoll() + Mth.lerp(part, oldRoll, roll));
    }
}
