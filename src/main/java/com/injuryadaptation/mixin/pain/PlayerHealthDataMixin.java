package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.EnumMap;
import java.util.Map;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.LimbStatistics;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stores fitted prosthetics and makes a fitted limb behave as a working one that can't be injured. */
@Mixin(value = PlayerHealthData.class, remap = false)
public abstract class PlayerHealthDataMixin implements Prosthetics.Holder {
    @Unique
    private static final String INJURY_ADAPTATION$TAG = "InjuryAdaptationProsthetics";

    @Unique
    private final Map<Limb, ItemStack> injuryAdaptation$prosthetics = new EnumMap<>(Limb.class);

    @Shadow
    private LimbStatistics ensureLimb(Limb limb) {
        throw new AssertionError();
    }

    @Override
    public Map<Limb, ItemStack> injuryAdaptation$prosthetics() {
        return injuryAdaptation$prosthetics;
    }

    @Override
    public boolean injuryAdaptation$isMissing(Limb limb) {
        return ((LimbStatisticsAccessor) ensureLimb(limb)).injuryAdaptation$isAmputated();
    }

    @Unique
    private boolean injuryAdaptation$fitted(Limb limb) {
        return !injuryAdaptation$prosthetics.isEmpty() && !Prosthetics.covering(this, limb).isEmpty();
    }

    @Inject(method = "isAmputated", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$countAsPresent(Limb limb, CallbackInfoReturnable<Boolean> cir) {
        if (injuryAdaptation$fitted(limb)) cir.setReturnValue(false);
    }

    @Inject(method = "getLimbMuscleHealth", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$strength(Limb limb, CallbackInfoReturnable<Float> cir) {
        if (injuryAdaptation$prosthetics.isEmpty()) return;
        if (Prosthetics.covering(this, limb).getItem() instanceof ProstheticItem item) {
            cir.setReturnValue(item.tier().strength());
        }
    }

    @Inject(method = "getLimbSkinHealth", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$skin(Limb limb, CallbackInfoReturnable<Float> cir) {
        if (injuryAdaptation$fitted(limb)) cir.setReturnValue(100.0F);
    }

    @Inject(method = {"setLimbFracture", "setLimbDislocation", "setLimbBleedRate", "setLimbInfection",
            "applyPain", "applySkinDamage"}, at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noInjury(Limb limb, float value, CallbackInfo ci) {
        if (value > 0 && injuryAdaptation$fitted(limb)) ci.cancel();
    }

    @Inject(method = {"applyMuscleDamage", "applyBleedDamage"}, at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noDamage(Limb limb, float value, Player player, CallbackInfo ci) {
        if (injuryAdaptation$fitted(limb)) ci.cancel();
    }

    @Inject(method = "setLimbShrapnell", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noShrapnel(Limb limb, int value, CallbackInfo ci) {
        if (value > 0 && injuryAdaptation$fitted(limb)) ci.cancel();
    }

    @Inject(method = "handleAmputation", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$alreadyGone(Limb limb, float damage, float threshold, Player player,
            CallbackInfoReturnable<Boolean> cir) {
        if (injuryAdaptation$fitted(limb)) cir.setReturnValue(false);
    }

    // Full data goes to the player, reduced data to everyone else; both need the prosthetics.
    @Inject(method = {"serializeNBT", "serilizeReducedNbt"}, at = @At("HEAD"))
    private void injuryAdaptation$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        CompoundTag fitted = new CompoundTag();
        injuryAdaptation$prosthetics.forEach((limb, stack) -> fitted.put(limb.name(), stack.save(new CompoundTag())));
        tag.put(INJURY_ADAPTATION$TAG, fitted);
    }

    @Inject(method = "deserializeNBT", at = @At("HEAD"))
    private void injuryAdaptation$load(CompoundTag tag, CallbackInfo ci) {
        if (!tag.contains(INJURY_ADAPTATION$TAG)) return;
        CompoundTag fitted = tag.getCompound(INJURY_ADAPTATION$TAG);
        injuryAdaptation$prosthetics.clear();
        for (Limb limb : Prosthetics.SLOTS) {
            if (fitted.contains(limb.name())) {
                ItemStack stack = ItemStack.of(fitted.getCompound(limb.name()));
                if (!stack.isEmpty()) injuryAdaptation$prosthetics.put(limb, stack);
            }
        }
    }
}
