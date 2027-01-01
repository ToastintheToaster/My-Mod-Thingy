package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.sound.SoundConfig;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollManager;
import javax.vecmath.Vector3f;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bodies stay where they fell. Ragdollified lets the player's own movement push every body nearby, and that includes the
 * player's own limp body and movement that only exists on paper, such as gravity while lying on the ground.
 */
@Pseudo
@Mixin(value = ClientRagdoll.class, remap = false)
public abstract class StillBodiesMixin {
    /** Blocks within a second. Faster ones are still tumbling, slower ones come to rest by themselves. */
    @Unique private static final double CREEPS = 0.45;
    @Unique private Vec3 injuryAdaptation$was;
    @Unique private int injuryAdaptation$creeping;

    @Inject(method = "applyPlayerCollisions", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noPush(CallbackInfo ci) {
        if (SoundConfig.STILL_BODIES.get()) ci.cancel();
    }

    @Inject(method = "nudgeOnPlayerWalk", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noNudge(CallbackInfoReturnable<Boolean> cir) {
        if (SoundConfig.STILL_BODIES.get()) cir.setReturnValue(false);
    }

    /** Whatever it is that keeps one creeping over the ground, it ends after a few seconds. */
    @Inject(method = "tick", at = @At("RETURN"))
    private void injuryAdaptation$rest(Vec3 camera, CallbackInfo ci) {
        ClientRagdoll self = (ClientRagdoll) (Object) this;
        if (!SoundConfig.STILL_BODIES.get() || self.getTicksExisted() % 20 != 0 || !self.isActivelySimulating()) return;
        Vector3f torso = self.getTorsoPosition();
        Vec3 now = new Vec3(torso.x, torso.y, torso.z);
        Vec3 was = injuryAdaptation$was;
        injuryAdaptation$was = now;
        boolean creeps = was != null && now.distanceTo(was) < CREEPS && !ClientRagdollManager.isDragging(self.getOriginalEntityId());
        injuryAdaptation$creeping = creeps ? injuryAdaptation$creeping + 1 : 0;
        if (injuryAdaptation$creeping >= 3) self.forceSettle();
    }
}
