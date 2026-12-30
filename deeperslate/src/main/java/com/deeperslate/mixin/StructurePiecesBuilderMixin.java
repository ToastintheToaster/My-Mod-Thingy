package com.deeperslate.mixin;

import com.deeperslate.world.Depths;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Keeps Minecraft's strongholds and mineshafts where they were, however deep the world gets. */
@Mixin(StructurePiecesBuilder.class)
public abstract class StructurePiecesBuilderMixin {
    @ModifyVariable(method = "moveBelowSeaLevel", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private int deeperslate$notTooDeep(int minY) {
        return minY == Depths.MIN_Y ? Depths.LOWEST_STRONGHOLD : minY;
    }
}
