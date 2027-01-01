package com.deeperslate.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dead Reacher has a body of its own, see Carcass. Ragdollified would put a second one made of six boxes there, hide the
 * real one while that exists, and show it again once it is gone.
 */
@Pseudo
@Mixin(targets = "com.raiiiden.ragdollified.config.RagdollifiedConfig", remap = false)
public abstract class RagdollifiedConfigMixin {
    @Inject(method = "isRagdollEnabledFor(Ljava/lang/String;Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private static void deeperslate$ownBody(String entity, boolean player, CallbackInfoReturnable<Boolean> cir) {
        if (!player && "deeperslate:reacher".equals(entity)) cir.setReturnValue(false);
    }
}
