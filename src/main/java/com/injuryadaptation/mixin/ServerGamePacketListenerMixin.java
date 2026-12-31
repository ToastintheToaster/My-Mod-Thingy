package com.injuryadaptation.mixin;

import com.injuryadaptation.rope.Ropes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Servers kick players who hang in the air. Someone on a rope isn't flying. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "noBlocksAround", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$onRope(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Ropes.isHolding(player)) cir.setReturnValue(false);
    }
}
