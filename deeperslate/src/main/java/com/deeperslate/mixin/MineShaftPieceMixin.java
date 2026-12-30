package com.deeperslate.mixin;

import com.deeperslate.world.Depths;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Mineshafts avoid the Deep Dark. Below the ancient cities there is nothing to avoid. */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces$MineShaftPiece")
public class MineShaftPieceMixin {
    @Redirect(method = "isInInvalidLocation", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Holder;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean deeperslate$allowDeep(Holder<Biome> biome, TagKey<Biome> blocking) {
        return ((StructurePiece) (Object) this).getBoundingBox().maxY() >= Depths.COLD_TOP && biome.is(blocking);
    }
}
