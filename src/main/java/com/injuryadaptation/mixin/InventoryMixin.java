package com.injuryadaptation.mixin;

import com.injuryadaptation.WorkingHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$workingHandSpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
        if (WorkingHand.remapsSlots(player)) {
            cir.setReturnValue(player.getMainHandItem().getDestroySpeed(state));
        }
    }
}
