package com.injuryadaptation.client.sound;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.client.FlatlineTone;
import net.adinvas.prototype_pain.client.SoundMenager;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Fades Minecraft's own music out while something is wrong, and back in once it has been over for a moment. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class MusicMute {
    /** Not quite zero: Minecraft stops silent sounds for good. */
    private static final float SILENT = 0.0001F;
    private static final float FADE_OUT = 1 / 30F;
    private static final float FADE_IN = 1 / 80F;
    private static final int CALM = 60;

    private static float loudness = 1;
    private static int calmFor = CALM;

    private MusicMute() {}

    /** What is left of the volume of Minecraft's music. */
    public static float factor() {
        return Math.max(SILENT, loudness);
    }

    private static boolean isTense() {
        return SoundConfig.MUTE_MUSIC.get() && (PlayerSounds.isPlaying() || FlatlineTone.isPlaying()
                || SoundMenager.painDrone != null && !SoundMenager.painDrone.isStopped()
                || SoundMenager.tinnitusSound != null && !SoundMenager.tinnitusSound.isStopped());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        calmFor = mc.level == null ? CALM : isTense() ? 0 : Math.min(CALM, calmFor + 1);
        float before = loudness;
        loudness = Mth.clamp(loudness + (calmFor < CALM ? -FADE_OUT : FADE_IN), 0, 1);
        if (loudness != before) mc.getSoundManager().updateSourceVolume(SoundSource.MUSIC, mc.options.getSoundSourceVolume(SoundSource.MUSIC));
    }
}
