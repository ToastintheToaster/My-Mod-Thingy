package com.injuryadaptation.mixin.pain;

import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = HealthScreen.class, remap = false)
public interface HealthScreenAccessor {
    @Accessor("target")
    Player injuryAdaptation$getTarget();

    @Accessor("listStartX")
    void injuryAdaptation$setListStartX(int x);

    @Accessor("listStartY")
    void injuryAdaptation$setListStartY(int y);
}
