package com.injuryadaptation.mixin;

import com.injuryadaptation.client.sound.MusicMute;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void injuryAdaptation$muteMusic(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        if (source == SoundSource.MUSIC && MusicMute.factor() < 1) cir.setReturnValue(cir.getReturnValueF() * MusicMute.factor());
    }
}
