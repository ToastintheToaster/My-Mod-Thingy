package com.injuryadaptation.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.Pose;
import com.injuryadaptation.Crawl;
import com.injuryadaptation.WorkingHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin implements WorkingHand.Holder, Crawl.Holder {
    @Unique
    private boolean injuryAdaptation$crawls;

    @Override
    public boolean injuryAdaptation$crawls() {
        return injuryAdaptation$crawls;
    }

    @Override
    public void injuryAdaptation$setCrawls(boolean crawls) {
        injuryAdaptation$crawls = crawls;
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$crawl(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!injuryAdaptation$crawls || !Crawl.isPossible(self)) return;
        self.setPose(Pose.SWIMMING);
        ci.cancel();
    }

    @Unique
    private boolean injuryAdaptation$switched;

    @Override
    public boolean injuryAdaptation$isSwitched() {
        return injuryAdaptation$switched;
    }

    @Override
    public void injuryAdaptation$setSwitched(boolean switched) {
        injuryAdaptation$switched = switched;
    }

    // Reads and writes must be remapped together, or items could be duplicated or lost.
    @ModifyVariable(method = "getItemBySlot", at = @At("HEAD"), argsOnly = true)
    private EquipmentSlot injuryAdaptation$remapGet(EquipmentSlot slot) {
        return WorkingHand.remap((Player) (Object) this, slot);
    }

    @ModifyVariable(method = "setItemSlot", at = @At("HEAD"), argsOnly = true)
    private EquipmentSlot injuryAdaptation$remapSet(EquipmentSlot slot) {
        return WorkingHand.remap((Player) (Object) this, slot);
    }

    @Inject(method = "getMainArm", at = @At("RETURN"), cancellable = true)
    private void injuryAdaptation$flipArm(CallbackInfoReturnable<HumanoidArm> cir) {
        if (WorkingHand.flipsArm((Player) (Object) this)) {
            cir.setReturnValue(cir.getReturnValue().getOpposite());
        }
    }

    // Vanilla asks the selected hotbar slot directly here.
    @Inject(method = "hasCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$correctTool(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (WorkingHand.remapsSlots(self)) {
            boolean correct = !state.requiresCorrectToolForDrops()
                    || self.getMainHandItem().isCorrectToolForDrops(state);
            // Forge's patched method posts this event too; other mods rely on it.
            cir.setReturnValue(ForgeEventFactory.doPlayerHarvestCheck(self, state, correct));
        }
    }
}
