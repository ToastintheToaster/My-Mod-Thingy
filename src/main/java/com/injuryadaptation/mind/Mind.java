package com.injuryadaptation.mind;

/** Fear and the state of shock absorbers, kept with Prototype: Pain's data. Implemented on PlayerHealthData. */
public interface Mind {
    /** 0 to 100. */
    float injuryAdaptation$fear();

    void injuryAdaptation$setFear(float fear);

    /** An explosion did this, so adrenaline can't prevent it. */
    void injuryAdaptation$knockOut();
}
