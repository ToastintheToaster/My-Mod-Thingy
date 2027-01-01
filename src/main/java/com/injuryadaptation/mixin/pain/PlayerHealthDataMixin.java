package com.injuryadaptation.mixin.pain;

import com.injuryadaptation.burnt.BurntSmoke;
import com.injuryadaptation.compat.Mauling;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.mind.Adrenaline;
import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.mind.Mind;
import com.injuryadaptation.prosthetic.ProstheticItem;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.temperature.FrozenLayer;
import com.injuryadaptation.temperature.HeatSources;
import com.injuryadaptation.wounds.Landing;
import com.injuryadaptation.wounds.Wounds;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.LimbStatistics;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.adinvas.prototype_pain.limbs.ThermalArmorHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stores fitted prosthetics and makes a fitted limb behave as a working one that can't be injured. */
@Mixin(value = PlayerHealthData.class, remap = false)
public abstract class PlayerHealthDataMixin implements Prosthetics.Holder, Wounds.Holder, Mind, Heart.Holder {
    @Unique
    private static final String INJURY_ADAPTATION$TAG = "InjuryAdaptationProsthetics";

    @Unique
    private final Map<Limb, ItemStack> injuryAdaptation$prosthetics = new EnumMap<>(Limb.class);

    @Unique
    private static final String INJURY_ADAPTATION$WOUNDS = "InjuryAdaptationWounds";

    @Unique
    private final float[] injuryAdaptation$burns = new float[Limb.values().length];

    @Unique
    private final float[] injuryAdaptation$frostbite = new float[Limb.values().length];

    @Unique
    private float injuryAdaptation$surroundings = 36.6F;

    @Unique
    private boolean injuryAdaptation$burning;

    @Shadow private boolean isBreathing;
    @Shadow private float temperature;
    @Shadow float envTemp;
    @Shadow private float BPM;
    @Shadow private float Oxygen;
    @Shadow private float brainHealth;
    @Shadow private int lifeSupportTimer;
    @Shadow private float contiousness;
    @Shadow private float contiousnessCap;

    @Shadow private boolean LastStand;
    @Shadow int lastStandAnim;

    @Unique
    private float injuryAdaptation$fear;

    @Unique
    private float injuryAdaptation$fibrillation;

    @Unique
    private boolean injuryAdaptation$passing;

    @Unique
    private float injuryAdaptation$strain;

    @Unique
    private float injuryAdaptation$exertion;

    /** The heart rate as it was, since Prototype: Pain works out a new one every tick. */
    @Unique
    private float injuryAdaptation$rate = 70;

    @Unique
    private float injuryAdaptation$brain = 100;

    /** Consciousness at the end of the last tick, before anything hit the player. */
    @Unique
    private float injuryAdaptation$awake = 100;

    @Unique
    private boolean injuryAdaptation$blasted;

    @Unique
    private boolean injuryAdaptation$carried;

    @Override
    public float injuryAdaptation$fibrillation() {
        return injuryAdaptation$fibrillation;
    }

    @Override
    public void injuryAdaptation$setFibrillation(float progress) {
        injuryAdaptation$fibrillation = progress;
    }

    @Override
    public boolean injuryAdaptation$isPassing() {
        return injuryAdaptation$passing;
    }

    @Override
    public void injuryAdaptation$setPassing(boolean passing) {
        injuryAdaptation$passing = passing;
    }

    @Override
    public float injuryAdaptation$strain() {
        return injuryAdaptation$strain;
    }

    @Override
    public void injuryAdaptation$setStrain(float strain) {
        injuryAdaptation$strain = strain;
    }

    @Override
    public float injuryAdaptation$exertion() {
        return injuryAdaptation$exertion;
    }

    @Override
    public void injuryAdaptation$setExertion(float exertion) {
        injuryAdaptation$exertion = exertion;
    }

    // The last stand brings the heart back along with everything else.
    @Inject(method = "tickUpdate", at = @At("HEAD"))
    private void injuryAdaptation$lastStand(ServerPlayer player, CallbackInfo ci) {
        injuryAdaptation$carried = player.isPassenger();
        injuryAdaptation$brain = brainHealth;
        if (lastStandAnim == 1 && !LastStand) injuryAdaptation$fibrillation = 0;
    }

    /**
     * Waking up is meant to throw others out of the player's pockets. It also closed the menu, the chat and everything else
     * of the one who wakes up, again and again while they are only half awake.
     */
    @Redirect(method = "tickUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;closeContainer()V", remap = true))
    private void injuryAdaptation$keepScreens(ServerPlayer other) {
        if (other.containerMenu != other.inventoryMenu) other.closeContainer();
    }

    @Inject(method = "recalculateConsciousness", at = @At("HEAD"))
    private void injuryAdaptation$dizzy(CallbackInfo ci) {
        contiousnessCap = Math.min(contiousnessCap, lifeSupportTimer > 0 ? 100 : Heart.mostConscious((PlayerHealthData) (Object) this));
    }

    @Override
    public float injuryAdaptation$fear() {
        return injuryAdaptation$fear;
    }

    @Override
    public void injuryAdaptation$setFear(float fear) {
        injuryAdaptation$fear = fear;
    }

    @Override
    public void injuryAdaptation$knockOut() {
        injuryAdaptation$blasted = true;
    }

    // Adrenaline keeps those who are still awake from passing out, unless a blast did it.
    @Inject(method = "recalculateConsciousness", at = @At("RETURN"))
    private void injuryAdaptation$holdOn(CallbackInfo ci) {
        if (injuryAdaptation$awake > Adrenaline.PASSED_OUT && !injuryAdaptation$blasted) {
            float least = Math.min(contiousnessCap, Adrenaline.holdsOn((PlayerHealthData) (Object) this));
            if (contiousness < least) contiousness = least;
        }
        injuryAdaptation$blasted = false;
        injuryAdaptation$awake = contiousness;
    }

    @Inject(method = "calculateBPM", at = @At("RETURN"))
    private void injuryAdaptation$racingHeart(CallbackInfo ci) {
        PlayerHealthData self = (PlayerHealthData) (Object) this;
        injuryAdaptation$rate = Heart.approach(injuryAdaptation$rate, Heart.goal(BPM, self, Fear.stage(self).heartRate), injuryAdaptation$fibrillation);
        BPM = injuryAdaptation$rate;
    }

    @Inject(method = "getCombinedBleed", at = @At("RETURN"), cancellable = true)
    private void injuryAdaptation$pressure(CallbackInfoReturnable<Float> cir) {
        PlayerHealthData self = (PlayerHealthData) (Object) this;
        float bleeding = cir.getReturnValueF() + Mauling.gushing(self);
        if (bleeding > 0) cir.setReturnValue(bleeding * Heart.flow(self));
    }

    // Decided here alone, so that nothing heals the brain or spares it while the heart stands still.
    @Inject(method = "calculateBrain", at = @At("RETURN"))
    private void injuryAdaptation$dyingBrain(CallbackInfo ci) {
        if (injuryAdaptation$fibrillation >= 1 && lifeSupportTimer <= 0) {
            brainHealth = Heart.dyingBrain(Math.min(injuryAdaptation$brain, 100), Oxygen, temperature);
        }
    }

    @Inject(method = "handleFallDamage", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$landing(float damage, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer faller && Landing.takesOver(faller)) ci.cancel();
    }

    @Inject(method = "updateTemperature", at = @At("RETURN"))
    private void injuryAdaptation$blizzard(Player player, CallbackInfo ci) {
        temperature = FrozenLayer.blizzard(player, temperature, ThermalArmorHandler.getArmorInsulation(player));
    }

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

    @Override
    public float[] injuryAdaptation$burns() {
        return injuryAdaptation$burns;
    }

    @Override
    public float[] injuryAdaptation$frostbite() {
        return injuryAdaptation$frostbite;
    }

    @Override
    public float injuryAdaptation$surroundings() {
        return injuryAdaptation$surroundings;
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
        ItemStack fitted = Prosthetics.covering(this, limb);
        if (fitted.getItem() instanceof ProstheticItem) cir.setReturnValue(ProstheticItem.strength(fitted));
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

    @Inject(method = "applyMuscleDamage", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$wear(Limb limb, float value, Player player, CallbackInfo ci) {
        if (!injuryAdaptation$fitted(limb)) return;
        Prosthetics.wear(player, limb, value);
        ci.cancel();
    }

    @Inject(method = "applyBleedDamage", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$noDamage(Limb limb, float value, Player player, CallbackInfo ci) {
        if (injuryAdaptation$fitted(limb)) ci.cancel();
    }

    /** Movement keys and jumping count as walking on broken legs, but not for someone who rides or is held by something. */
    @Inject(method = "onLegUse", at = @At("HEAD"), cancellable = true)
    private void injuryAdaptation$offTheGround(CallbackInfo ci) {
        if (injuryAdaptation$carried) ci.cancel();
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

    // Right after the tick assumes the player can breathe, so everything later treats smoke like water.
    @Inject(method = "tickUpdate", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER,
            target = "Lnet/adinvas/prototype_pain/limbs/PlayerHealthData;isBreathing:Z"))
    private void injuryAdaptation$smoke(ServerPlayer player, CallbackInfo ci) {
        if (BurntSmoke.isChoking(player) || injuryAdaptation$fibrillation >= 1) isBreathing = false;
    }

    @Inject(method = "getAmbientTemperature", at = @At("RETURN"), cancellable = true)
    private void injuryAdaptation$heatSources(Player player, CallbackInfoReturnable<Float> cir) {
        injuryAdaptation$surroundings = HeatSources.warm(player, FrozenLayer.cool(player, cir.getReturnValue()));
        cir.setReturnValue(injuryAdaptation$surroundings);
    }

    @Inject(method = "tickUpdate", at = @At("RETURN"))
    private void injuryAdaptation$wounds(ServerPlayer player, CallbackInfo ci) {
        Wounds.tick(player, (PlayerHealthData) (Object) this);
        Heart.tick(player, (PlayerHealthData) (Object) this);
    }

    // Fire picks its limbs at random inside this method, so note the skin damage it does to each.
    @Inject(method = "handleFireDamage", at = @At("HEAD"))
    private void injuryAdaptation$fireStarts(float damage, Player player, CallbackInfo ci) {
        injuryAdaptation$burning = true;
    }

    @Inject(method = "handleFireDamage", at = @At("RETURN"))
    private void injuryAdaptation$fireEnds(float damage, Player player, CallbackInfo ci) {
        injuryAdaptation$burning = false;
    }

    @Inject(method = "applySkinDamage", at = @At("RETURN"))
    private void injuryAdaptation$burn(Limb limb, float damage, CallbackInfo ci) {
        if (injuryAdaptation$burning) Wounds.addBurn((PlayerHealthData) (Object) this, limb, damage);
    }

    // Broken and dislocated hands used to drop whatever they held. Now only the muscle decides.
    @Redirect(method = "applyPenalties", at = @At(value = "INVOKE",
            target = "Lnet/adinvas/prototype_pain/limbs/PlayerHealthData;getLimbFracture(Lnet/adinvas/prototype_pain/limbs/Limb;)F"))
    private float injuryAdaptation$fractureKeepsGrip(PlayerHealthData self, Limb hand) {
        return 0;
    }

    @Redirect(method = "applyPenalties", at = @At(value = "INVOKE",
            target = "Lnet/adinvas/prototype_pain/limbs/PlayerHealthData;getLimbDislocated(Lnet/adinvas/prototype_pain/limbs/Limb;)F"))
    private float injuryAdaptation$dislocationKeepsGrip(PlayerHealthData self, Limb hand) {
        return 0;
    }

    @Inject(method = "copyFrom", at = @At("RETURN"))
    private void injuryAdaptation$copyWounds(PlayerHealthData other, CallbackInfo ci) {
        System.arraycopy(((Wounds.Holder) other).injuryAdaptation$burns(), 0, injuryAdaptation$burns, 0, injuryAdaptation$burns.length);
        System.arraycopy(((Wounds.Holder) other).injuryAdaptation$frostbite(), 0, injuryAdaptation$frostbite, 0, injuryAdaptation$frostbite.length);
        injuryAdaptation$fear = ((Mind) other).injuryAdaptation$fear();
        Heart.Holder heart = (Heart.Holder) other;
        injuryAdaptation$fibrillation = heart.injuryAdaptation$fibrillation();
        injuryAdaptation$passing = heart.injuryAdaptation$isPassing();
        injuryAdaptation$strain = heart.injuryAdaptation$strain();
        injuryAdaptation$rate = other.getBPM();
    }

    @Inject(method = "resetToDefaults", at = @At("RETURN"))
    private void injuryAdaptation$clearWounds(CallbackInfo ci) {
        Arrays.fill(injuryAdaptation$burns, 0);
        Arrays.fill(injuryAdaptation$frostbite, 0);
        injuryAdaptation$fear = 0;
        injuryAdaptation$fibrillation = 0;
        injuryAdaptation$strain = 0;
        injuryAdaptation$exertion = 0;
        injuryAdaptation$rate = 70;
        injuryAdaptation$awake = 100;
    }

    // Insulation slows every temperature change; without this, warm clothes would keep a freezing player cold.
    @Redirect(method = "updateTemperature", at = @At(value = "INVOKE",
            target = "Lnet/adinvas/prototype_pain/limbs/ThermalArmorHandler;getArmorInsulation(Lnet/minecraft/world/entity/player/Player;)F"))
    private float injuryAdaptation$letHeatIn(Player player) {
        boolean warmingUp = temperature < 36.6F && envTemp > temperature;
        return warmingUp ? 0.0F : ThermalArmorHandler.getArmorInsulation(player);
    }

    // Full data goes to the player, reduced data to everyone else; both need the prosthetics.
    @Inject(method = {"serializeNBT", "serilizeReducedNbt"}, at = @At("HEAD"))
    private void injuryAdaptation$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        CompoundTag fitted = new CompoundTag();
        injuryAdaptation$prosthetics.forEach((limb, stack) -> fitted.put(limb.name(), stack.save(new CompoundTag())));
        tag.put(INJURY_ADAPTATION$TAG, fitted);
        CompoundTag wounds = new CompoundTag();
        for (Limb limb : Limb.values()) {
            if (injuryAdaptation$burns[limb.ordinal()] > 0) wounds.putFloat("Burn" + limb.name(), injuryAdaptation$burns[limb.ordinal()]);
            if (injuryAdaptation$frostbite[limb.ordinal()] > 0) wounds.putFloat("Frost" + limb.name(), injuryAdaptation$frostbite[limb.ordinal()]);
        }
        tag.put(INJURY_ADAPTATION$WOUNDS, wounds);
        tag.putFloat("InjuryAdaptationFear", injuryAdaptation$fear);
        tag.putFloat("InjuryAdaptationFibrillation", injuryAdaptation$fibrillation);
        tag.putBoolean("InjuryAdaptationPassing", injuryAdaptation$passing);
        tag.putFloat("InjuryAdaptationStrain", injuryAdaptation$strain);
    }

    @Inject(method = "deserializeNBT", at = @At("HEAD"))
    private void injuryAdaptation$load(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains("InjuryAdaptationFibrillation")) injuryAdaptation$fibrillation = tag.getFloat("InjuryAdaptationFibrillation");
        injuryAdaptation$passing = tag.getBoolean("InjuryAdaptationPassing");
        injuryAdaptation$strain = tag.getFloat("InjuryAdaptationStrain");
        if (tag.contains("BPM")) injuryAdaptation$rate = tag.getFloat("BPM");
        if (tag.contains("InjuryAdaptationFear")) injuryAdaptation$fear = tag.getFloat("InjuryAdaptationFear");
        if (tag.contains(INJURY_ADAPTATION$WOUNDS)) {
            CompoundTag wounds = tag.getCompound(INJURY_ADAPTATION$WOUNDS);
            for (Limb limb : Limb.values()) {
                injuryAdaptation$burns[limb.ordinal()] = wounds.getFloat("Burn" + limb.name());
                injuryAdaptation$frostbite[limb.ordinal()] = wounds.getFloat("Frost" + limb.name());
            }
        }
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
