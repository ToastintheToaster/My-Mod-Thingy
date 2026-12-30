package com.injuryadaptation.client;

import net.adinvas.prototype_pain.limbs.Limb;
import org.jetbrains.annotations.Nullable;

/** Implemented on Prototype: Pain's info box: the limb whose skin and muscle it shows. */
public interface LimbInBox {
    @Nullable
    Limb injuryAdaptation$shownLimb();
}
