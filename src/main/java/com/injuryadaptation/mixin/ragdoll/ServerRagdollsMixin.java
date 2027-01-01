package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.compat.Mauling;
import com.raiiiden.ragdollifiedreactions.Trigger;
import com.raiiiden.ragdollifiedreactions.server.ServerRagdolls;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Going limp is no way out of a Reacher's grip, by key or by being hit. */
@Pseudo
@Mixin(value = ServerRagdolls.class, remap = false)
public abstract class ServerRagdollsMixin {
    @Inject(method = "requestStart", at = @At("HEAD"), cancellable = true)
    private static void injuryAdaptation$held(ServerPlayer player, Trigger trigger, Vec3 launch, CallbackInfo ci) {
        if (Mauling.isHeld(player)) ci.cancel();
    }

    @Inject(method = "begin(Lnet/minecraft/server/level/ServerPlayer;Lcom/raiiiden/ragdollifiedreactions/Trigger;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"), cancellable = true)
    private static void injuryAdaptation$stillHeld(ServerPlayer player, Trigger trigger, Vec3 launch, Vec3 from, CallbackInfo ci) {
        if (Mauling.isHeld(player)) ci.cancel();
    }
}
