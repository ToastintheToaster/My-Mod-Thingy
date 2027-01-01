package com.deeperslate.mixin;

import com.deeperslate.monster.Reacher;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever a Reacher pins to the floor lies there. */
@Mixin(value = Player.class, priority = 900)
public abstract class PlayerMixin {
    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void deeperslate$pinned(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!(self.getVehicle() instanceof Reacher reacher) || !reacher.isMauling()) return;
        self.setPose(Pose.SWIMMING);
        ci.cancel();
    }
}
