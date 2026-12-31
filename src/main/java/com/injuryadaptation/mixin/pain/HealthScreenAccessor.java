package com.injuryadaptation.mixin.pain;

import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.client.ticksounds.HeartBeatSound;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = HealthScreen.class, remap = false)
public interface HealthScreenAccessor {
    @Accessor("target")
    Player injuryAdaptation$getTarget();

    @Accessor("target")
    void injuryAdaptation$setTarget(Player target);

    @Accessor("heartBeatSound")
    void injuryAdaptation$setHeartBeatSound(HeartBeatSound sound);

    @Accessor("listStartX")
    void injuryAdaptation$setListStartX(int x);

    @Accessor("listStartY")
    void injuryAdaptation$setListStartY(int y);
}
