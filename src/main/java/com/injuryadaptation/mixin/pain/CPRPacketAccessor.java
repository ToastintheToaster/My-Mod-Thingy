package com.injuryadaptation.mixin.pain;

import java.util.UUID;
import net.adinvas.prototype_pain.network.CPRPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CPRPacket.class, remap = false)
public interface CPRPacketAccessor {
    @Accessor("target")
    UUID injuryAdaptation$getTarget();

    @Accessor("success")
    CPRPacket.Success injuryAdaptation$getSuccess();
}
