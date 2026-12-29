package com.injuryadaptation.mixin;

import com.injuryadaptation.client.ClientState;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Shadow private BlockPos destroyBlockPos;
    @Shadow private float destroyProgress;
    @Shadow private boolean isDestroying;

    // Saved locally too, so resuming works before the server's copy arrives.
    @Inject(method = "stopDestroyBlock", at = @At("HEAD"))
    private void injuryAdaptation$onStop(CallbackInfo ci) {
        injuryAdaptation$save();
    }

    @Inject(method = "startDestroyBlock", at = @At("HEAD"))
    private void injuryAdaptation$beforeStart(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        injuryAdaptation$save();
    }

    @Inject(method = "startDestroyBlock", at = @At("RETURN"))
    private void injuryAdaptation$afterStart(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (isDestroying && destroyProgress == 0.0F && destroyBlockPos.equals(pos)) {
            destroyProgress = ClientState.getProgress(pos);
        }
    }

    @Unique
    private void injuryAdaptation$save() {
        if (isDestroying && destroyProgress > 0.02F && destroyProgress < 1.0F) {
            ClientState.setProgress(destroyBlockPos, destroyProgress);
        }
    }
}
