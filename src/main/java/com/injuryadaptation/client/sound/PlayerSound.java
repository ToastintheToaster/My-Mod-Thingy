package com.injuryadaptation.client.sound;

import com.injuryadaptation.InjuryAdaptation;
import com.mojang.blaze3d.audio.OggAudioStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.Util;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;

/** Plays a file from the player's computer through the game's own sound system, fading in and out. */
final class PlayerSound extends AbstractTickableSoundInstance {
    static final ResourceLocation ID = new ResourceLocation(InjuryAdaptation.MOD_ID, "player_sound");
    private static final float FADE_IN = 1 / 10.0F;
    private static final float FADE_OUT = 1 / 50.0F;

    final Path file;
    private final boolean repeat;
    private float fade;
    private boolean ending;
    /** Loading takes a moment; until this has passed, "not playing yet" does not mean "finished". */
    int age;

    PlayerSound(Path file, boolean repeat) {
        super(SoundEvent.createVariableRangeEvent(ID), SoundSource.PLAYERS, RandomSource.create());
        this.file = file;
        this.repeat = repeat;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.looping = false;
        this.volume = 0.01F;
        this.sound = new Sound(ID.toString(), ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
    }

    /** The game looks sounds up by name; this one comes from a file instead. */
    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        return new WeighedSoundEvents(ID, null);
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return open(file, repeat);
            } catch (IOException | RuntimeException e) {
                SoundFiles.LOGGER.warn("Could not play {}: {}", file.getFileName(), e.toString());
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor());
    }

    static AudioStream open(Path file, boolean repeat) throws IOException {
        if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3")) return new Mp3Stream(file, repeat);
        return repeat ? new LoopingAudioStream(OggAudioStream::new, Files.newInputStream(file))
                : new OggAudioStream(Files.newInputStream(file));
    }

    void fadeOut() {
        ending = true;
    }

    boolean isEnding() {
        return ending || isStopped();
    }

    void cut() {
        stop();
    }

    @Override
    public void tick() {
        fade = ending ? fade - FADE_OUT : Math.min(1, fade + FADE_IN);
        if (fade <= 0) stop();
        else volume = Math.max(0.01F, fade * SoundConfig.VOLUME.get().floatValue());
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
