package com.injuryadaptation.client.sound;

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
    UNCONSCIOUS(h -> h.getContiousness() <= 10, h -> h.getContiousness() <= 15),
    BLOOD_LOSS(h -> h.getBloodVolume() < 3.5F, h -> h.getBloodVolume() < 3.8F),
    INTENSE_PAIN(h -> h.getTotalPain() > 75, h -> h.getTotalPain() > 55),
    FREEZING(h -> h.getTemperature() < 33, h -> h.getTemperature() < 34),
    BROKEN_BONE(null, null);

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

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
