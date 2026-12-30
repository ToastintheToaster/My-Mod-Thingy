package com.injuryadaptation.client.sound;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.wounds.Wounds;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Watches the player's condition and plays their own sound for the most serious thing going on. Only they hear it. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class PlayerSounds {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Set<SoundTrigger> ACTIVE = EnumSet.noneOf(SoundTrigger.class);
    @Nullable private static PlayerSound playing;
    @Nullable private static SoundTrigger playingFor;
    @Nullable private static PlayerSound preview;
    private static Player lastPlayer;
    private static boolean wasAlive;
    private static int limbsMissing;
    private static int bonesBroken;

    private PlayerSounds() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            finish();
            ACTIVE.clear();
            lastPlayer = null;
            return;
        }
        Player player = mc.player;
        if (player == null || mc.isPaused()) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;

        int missing = 0;
        int broken = 0;
        for (Limb limb : Limb.values()) {
            if (((Prosthetics.Holder) health).injuryAdaptation$isMissing(limb)) missing++;
            if (health.getLimbFracture(limb) > 0) broken++;
        }
        boolean alive = player.isAlive();
        if (player != lastPlayer) {
            // Joined or respawned: what is already wrong isn't news. Health arrives a moment later.
            lastPlayer = player;
            wasAlive = alive;
            limbsMissing = missing;
            bonesBroken = broken;
        } else if (player.tickCount > 40) {
            if (wasAlive && !alive) moment(SoundTrigger.DEATH);
            else if (missing > limbsMissing) moment(SoundTrigger.LIMB_LOST);
            else if (broken > bonesBroken) moment(SoundTrigger.BROKEN_BONE);
        }
        wasAlive = alive;
        limbsMissing = missing;
        bonesBroken = broken;

        SoundTrigger wanted = null;
        for (SoundTrigger trigger : SoundTrigger.values()) {
            if (trigger.isMoment()) continue;
            boolean applies = alive && trigger.applies(health, ACTIVE.contains(trigger));
            if (!applies) {
                ACTIVE.remove(trigger);
            } else {
                boolean started = ACTIVE.add(trigger);
                // Looking for files only when something starts keeps this cheap.
                if (wanted == null && (trigger == playingFor || (started || playing == null && player.tickCount % 20 == 0)
                        && !SoundFiles.list(trigger).isEmpty())) wanted = trigger;
            }
        }
        if (playing != null && playing.isStopped()) finish();
        if (playingFor != null && playingFor.isMoment()) {
            if (mc.getSoundManager().isActive(playing) || playing.age++ < 40) return;
            finish();
        }
        if (playingFor != null && !ACTIVE.contains(playingFor)) finish();
        if (wanted != null && (playingFor == null || wanted.ordinal() < playingFor.ordinal())) start(wanted, true);
    }

    /** Plays on top of anything else: the player's own sound, or one of Minecraft's cave noises. */
    public static void brainFlash() {
        Path file = SoundFiles.pick(SoundTrigger.BRAIN_FLASH, RANDOM);
        Minecraft.getInstance().getSoundManager().play(file != null ? new PlayerSound(file, false)
                : SimpleSoundInstance.forUI(SoundEvents.AMBIENT_CAVE.value(), 0.8F + RANDOM.nextFloat() * 0.3F,
                        SoundConfig.VOLUME.get().floatValue()));
    }

    private static void moment(SoundTrigger trigger) {
        // A broken bone doesn't interrupt something more serious.
        if (playingFor == null || trigger.ordinal() < playingFor.ordinal()) start(trigger, false);
    }

    private static void start(SoundTrigger trigger, boolean repeat) {
        Path file = SoundFiles.pick(trigger, RANDOM);
        if (file == null) return;
        finish();
        playing = new PlayerSound(file, repeat);
        playingFor = trigger;
        Minecraft.getInstance().getSoundManager().play(playing);
    }

    private static void finish() {
        if (playing != null) playing.fadeOut();
        playing = null;
        playingFor = null;
    }

    static void preview(@Nullable Path file) {
        if (preview != null) preview.cut();
        preview = file == null ? null : new PlayerSound(file, false);
        if (preview != null) Minecraft.getInstance().getSoundManager().play(preview);
    }

    static boolean isPreviewing(SoundTrigger trigger) {
        return preview != null && !preview.isStopped() && (preview.age < 20 || Minecraft.getInstance().getSoundManager().isActive(preview))
                && preview.file.startsWith(SoundFiles.folder(trigger));
    }

    static void tickPreview() {
        if (preview != null) preview.age++;
    }

    /** What is playing right now, for tests and troubleshooting. */
    @Nullable
    public static SoundTrigger current() {
        return playingFor;
    }
}
