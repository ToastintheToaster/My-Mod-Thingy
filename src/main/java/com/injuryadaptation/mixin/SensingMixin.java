package com.injuryadaptation.mixin;

import com.injuryadaptation.Config;
import com.injuryadaptation.zombie.BreakInGoal;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zombies see players through glass. Tinted glass still hides them. */
@Mixin(Sensing.class)
public abstract class SensingMixin {
    @Shadow @Final private Mob mob;

    @Inject(method = "hasLineOfSight", at = @At("RETURN"), cancellable = true)
    private void injuryAdaptation$glass(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !(mob instanceof Zombie) || mob instanceof ZombifiedPiglin || !(target instanceof Player)
                || !Config.ZOMBIES_BREAK_IN.get()) return;
        if (BreakInGoal.seesThroughGlass(mob, target)) cir.setReturnValue(true);
    }
}
