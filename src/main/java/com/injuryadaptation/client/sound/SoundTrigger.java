package com.injuryadaptation.client.sound;

import com.injuryadaptation.mind.Fear;
import java.util.Locale;
import java.util.function.Predicate;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import org.jetbrains.annotations.Nullable;

/** What can start one of the player's own sounds. Earlier ones win when several apply at once. */
public enum SoundTrigger {
    DEATH(null, null),
    LIMB_LOST(null, null),
    /** Has a sound of its own when the player hasn't chosen one. */
    BRAIN_FLASH(null, null),
    BRAIN_DEATH(h -> h.getBrainHealth() < 30, h -> h.getBrainHealth() < 35),
    LOW_OXYGEN(h -> h.getOxygen() < 40, h -> h.getOxygen() < 55),
    OVERDOSE(h -> h.getNetOpiodids() > 90, h -> h.getNetOpiodids() > 75),
    LARGE_BLOOD_LOSS(h -> h.getBloodVolume() < 2.8F, h -> h.getBloodVolume() < 3.0F),
    SHOCK(h -> h.getShock() > 0.5F, h -> h.getShock() > 0.35F),
    UNCONSCIOUS(h -> h.getContiousness() <= 10, h -> h.getContiousness() <= 15),
    BLOOD_LOSS(h -> h.getBloodVolume() < 3.5F, h -> h.getBloodVolume() < 3.8F),
    HEAVY_BLEEDING(h -> h.getCombinedBleed() * 1200 > 0.8F, h -> h.getCombinedBleed() * 1200 > 0.5F),
    HEATSTROKE(h -> h.getTemperature() > 40, h -> h.getTemperature() > 39.3F),
    INTENSE_PAIN(h -> h.getTotalPain() > 75, h -> h.getTotalPain() > 55),
    FREEZING(h -> h.getTemperature() < 33, h -> h.getTemperature() < 34),
    TERROR(h -> Fear.stage(h).ordinal() >= 4, h -> Fear.stage(h).ordinal() >= 3),
    ADRENALINE(h -> h.getAdrenaline() > 65, h -> h.getAdrenaline() > 25),
    INFECTION(h -> h.getMaxInfection() > 50, h -> h.getMaxInfection() > 40),
    WITHDRAWAL(h -> h.getNetOpiodids() < -20, h -> h.getNetOpiodids() < -12),
    FEAR(h -> Fear.stage(h).ordinal() >= 2, h -> Fear.stage(h).ordinal() >= 1);

    private static final java.util.Set<SoundTrigger> BLEEDING = java.util.EnumSet.of(LARGE_BLOOD_LOSS, BLOOD_LOSS, HEAVY_BLEEDING);

    @Nullable private final Predicate<PlayerHealthData> starts;
    @Nullable private final Predicate<PlayerHealthData> continues;

    SoundTrigger(@Nullable Predicate<PlayerHealthData> starts, @Nullable Predicate<PlayerHealthData> continues) {
        this.starts = starts;
        this.continues = continues;
    }

    /** Plays once from start to finish, rather than for as long as something lasts. */
    public boolean isMoment() {
        return starts == null;
    }

    /** The limit for stopping is looser than for starting, so sounds don't flicker on and off. */
    boolean applies(PlayerHealthData health, boolean alreadyActive) {
        Predicate<PlayerHealthData> test = alreadyActive ? continues : starts;
        return test != null && test.test(health);
    }

    /** Sounds for bleeding play along with whatever else is wrong. */
    boolean isBleeding() {
        return BLEEDING.contains(this);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
