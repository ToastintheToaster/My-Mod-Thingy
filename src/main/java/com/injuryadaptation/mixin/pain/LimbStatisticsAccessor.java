package com.injuryadaptation.mixin.pain;

import net.adinvas.prototype_pain.limbs.LimbStatistics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = LimbStatistics.class, remap = false)
public interface LimbStatisticsAccessor {
    @Accessor("amputated")
    boolean injuryAdaptation$isAmputated();
}
