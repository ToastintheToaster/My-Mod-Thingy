package com.injuryadaptation.mixin;

import com.injuryadaptation.MiningProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla measures mining as (ticks since start) x (current speed). This tracks the real
 * accumulated progress and moves the start tick so vanilla's own checks agree with it.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow protected ServerLevel level;
    @Shadow @Final protected ServerPlayer player;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private int destroyProgressStart;
    @Shadow private BlockPos destroyPos;
    @Shadow private int gameTicks;

    @Unique
    private float injuryAdaptation$progress;

    @Inject(method = "tick", at = @At("HEAD"))
    private void injuryAdaptation$accumulate(CallbackInfo ci) {
        if (!isDestroyingBlock) return;
        injuryAdaptation$progress += injuryAdaptation$speed();
        injuryAdaptation$alignStart();
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void injuryAdaptation$beforeAction(BlockPos pos, ServerboundPlayerActionPacket.Action action,
            Direction face, int maxBuildHeight, int sequence, CallbackInfo ci) {
        if (!isDestroyingBlock) return;
        if (action == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) {
            injuryAdaptation$alignStart();
        } else if (!player.isCreative()) {
            // Aborted, or moved on to another block.
            MiningProgress.save(level, destroyPos, injuryAdaptation$progress);
        }
    }

    @Inject(method = "handleBlockBreakAction", at = @At("RETURN"))
    private void injuryAdaptation$afterAction(BlockPos pos, ServerboundPlayerActionPacket.Action action,
            Direction face, int maxBuildHeight, int sequence, CallbackInfo ci) {
        // The start tick only equals the current tick if vanilla accepted this start.
        if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK && isDestroyingBlock
                && destroyProgressStart == gameTicks && destroyPos.equals(pos)) {
            injuryAdaptation$progress = MiningProgress.get(level, pos);
            injuryAdaptation$alignStart();
        }
    }

    @Unique
    private float injuryAdaptation$speed() {
        return level.getBlockState(destroyPos).getDestroyProgress(player, level, destroyPos);
    }

    @Unique
    private void injuryAdaptation$alignStart() {
        float speed = injuryAdaptation$speed();
        if (speed > 0.0F) {
            destroyProgressStart = gameTicks - (int) (injuryAdaptation$progress / speed);
        }
    }
}
