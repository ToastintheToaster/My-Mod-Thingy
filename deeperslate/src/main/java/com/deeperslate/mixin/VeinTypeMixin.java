package com.deeperslate.mixin;

import com.deeperslate.world.Depths;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Large copper and iron veins follow the stone and deepslate layers to their new heights. */
@Mixin(targets = "net.minecraft.world.level.levelgen.OreVeinifier$VeinType")
public abstract class VeinTypeMixin {
    @Shadow @Final @Mutable int minY;
    @Shadow @Final @Mutable int maxY;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void deeperslate$stretch(CallbackInfo ci) {
        minY = Depths.stretch(minY);
        maxY = Depths.stretch(maxY);
    }
}
