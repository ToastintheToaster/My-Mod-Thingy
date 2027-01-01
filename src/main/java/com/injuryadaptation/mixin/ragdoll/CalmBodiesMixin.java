package com.injuryadaptation.mixin.ragdoll;

import com.injuryadaptation.client.BodyCalm;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps bodies from flinging themselves about, whatever pushed them. Just before every step of the physics. */
@Pseudo
@Mixin(value = ClientRagdoll.class, remap = false)
public abstract class CalmBodiesMixin {
    @Unique private final BodyCalm injuryAdaptation$calm = new BodyCalm();

    @Inject(method = "tick", at = @At("RETURN"))
    private void injuryAdaptation$calm(Vec3 camera, CallbackInfo ci) {
        injuryAdaptation$calm.tick((ClientRagdoll) (Object) this);
    }
}
