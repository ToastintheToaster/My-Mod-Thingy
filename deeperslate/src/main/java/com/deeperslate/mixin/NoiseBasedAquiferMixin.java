package com.deeperslate.mixin;

import com.deeperslate.world.Depths;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Underground lakes: more of them are lava in the hot deepslate, and all of them are frozen solid in the cold layer. */
@Mixin(Aquifer.NoiseBasedAquifer.class)
public abstract class NoiseBasedAquiferMixin {
    @Shadow @Final private DensityFunction lavaNoise;

    @Inject(method = "computeFluidType", at = @At("RETURN"), cancellable = true)
    private void deeperslate$lakes(int x, int y, int z, Aquifer.FluidStatus status, int level, CallbackInfoReturnable<BlockState> cir) {
        // Marker levels for "no fluid here" are far below any world.
        if (level < Depths.MIN_Y || level > Depths.DEEPSLATE_TOP) return;
        boolean lava = cir.getReturnValue().is(Blocks.LAVA);
        if (level < Depths.COLD_TOP) {
            cir.setReturnValue((lava ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).defaultBlockState());
        } else if (!lava && Math.abs(lavaNoise.compute(new DensityFunction.SinglePointContext(
                Math.floorDiv(x, 64), Math.floorDiv(y, 40), Math.floorDiv(z, 64)))) > 0.1) {
            cir.setReturnValue(Blocks.LAVA.defaultBlockState());
        }
    }
}
