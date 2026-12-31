package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Registry;
import com.injuryadaptation.client.sound.SoundConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The long tone of a heart monitor without a heartbeat. Loud at first, then quieter in the background until the heart beats again. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class FlatlineTone extends AbstractTickableSoundInstance {
    private static final float LOUD = 0.5F;
    private static final float QUIET = 0.16F;
    private static final int LOUD_TICKS = 80;
    private static FlatlineTone playing;
    private int age;

    private FlatlineTone() {
        super(Registry.FLATLINE.get(), SoundSource.PLAYERS, RandomSource.create());
        looping = true;
        delay = 0;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = LOUD * loudness();
    }

    private static float loudness() {
        return SoundConfig.VOLUME.get().floatValue();
    }

    /** The player's own heart, or the one a defibrillator is connected to. */
    private static boolean isFlat() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !SoundConfig.FLATLINE_TONE.get()) return false;
        if (mc.screen instanceof DefibrillatorScreen screen && screen.isFlat()) return true;
        return Heartbeat.PULSE.isStopped() && (mc.player.isAlive() || MindOverlay.isShown());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        if (!isFlat()) {
            playing = null;
        } else if (playing == null) {
            playing = new FlatlineTone();
            Minecraft.getInstance().getSoundManager().play(playing);
        }
    }

    public static boolean isPlaying() {
        return playing != null && Minecraft.getInstance().getSoundManager().isActive(playing);
    }

    @Override
    public void tick() {
        if (playing != this) {
            // A short fade instead of a click.
            volume -= 0.12F;
            if (volume <= 0) stop();
            return;
        }
        age++;
        float goal = (age < LOUD_TICKS ? LOUD : QUIET) * loudness();
        volume = Math.max(0.001F, Mth.approach(volume, goal, 0.012F));
    }
}
