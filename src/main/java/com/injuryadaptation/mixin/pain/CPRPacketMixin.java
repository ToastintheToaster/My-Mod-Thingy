package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.heart.Heart;
import java.util.function.Supplier;
import net.adinvas.prototype_pain.network.CPRPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chest compressions also push fibrillation back. */
@Mixin(value = CPRPacket.class, remap = false)
public abstract class CPRPacketMixin {
    @Inject(method = "handle", at = @At("HEAD"))
    private static void injuryAdaptation$pump(CPRPacket msg, Supplier<NetworkEvent.Context> ctx, CallbackInfo ci) {
        CPRPacketAccessor press = (CPRPacketAccessor) msg;
        ctx.get().enqueueWork(() -> {
            ServerPlayer helper = ctx.get().getSender();
            Player target = helper == null ? null : helper.level().getPlayerByUUID(press.injuryAdaptation$getTarget());
            if (target != null) Heart.compress(helper, target, press.injuryAdaptation$getSuccess());
        });
    }
}
