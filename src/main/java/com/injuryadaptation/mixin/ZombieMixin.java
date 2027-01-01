package com.injuryadaptation.mixin;

import com.injuryadaptation.zombie.ZombieLegs;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Zombie.class)
public abstract class ZombieMixin implements ZombieLegs.Holder {
    @Unique
    private int injuryAdaptation$legs;

    @Override
    public int injuryAdaptation$legs() {
        return injuryAdaptation$legs;
    }

    @Override
    public void injuryAdaptation$setLegs(int legs) {
        injuryAdaptation$legs = legs;
    }
}
