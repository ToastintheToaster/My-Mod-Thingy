package com.deeperslate.mixin;

import com.deeperslate.client.DepthCulling;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stops the search for visible terrain at sections far above or below, so they are neither built nor drawn. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "getRelativeFrom", at = @At("HEAD"), cancellable = true, require = 0)
    private void deeperslate$skipFarLayers(BlockPos camera, ChunkRenderDispatcher.RenderChunk section, Direction side,
            CallbackInfoReturnable<ChunkRenderDispatcher.RenderChunk> cir) {
        if (DepthCulling.hidden(camera.getY(), section.getRelativeOrigin(side).getY())) cir.setReturnValue(null);
    }
}
