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
    /** One sound at a time each. Bleeding has its own, so it plays along with everything else. */
    private static final Channel MAIN = new Channel(false);
    private static final Channel BLEEDING = new Channel(true);
    @Nullable private static PlayerSound preview;
    private static Player lastPlayer;
    private static boolean wasAlive;
    private static int limbsMissing;

    private PlayerSounds() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            MAIN.finish();
            BLEEDING.finish();
            ACTIVE.clear();
            lastPlayer = null;
            return;
        }
        Player player = mc.player;
        if (player == null || mc.isPaused()) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;

        int missing = 0;
        for (Limb limb : Limb.values()) {
            if (((Prosthetics.Holder) health).injuryAdaptation$isMissing(limb)) missing++;
        }
        boolean alive = player.isAlive();
        if (player != lastPlayer) {
            // Joined or respawned: what is already wrong isn't news. Health arrives a moment later.
            lastPlayer = player;
            wasAlive = alive;
            limbsMissing = missing;
        } else if (player.tickCount > 40) {
            if (wasAlive && !alive) MAIN.moment(SoundTrigger.DEATH);
            else if (missing > limbsMissing) MAIN.moment(SoundTrigger.LIMB_LOST);
        }
        wasAlive = alive;
        limbsMissing = missing;

        MAIN.tick(player, health, alive);
        BLEEDING.tick(player, health, alive);
    }

    private static final class Channel {
        private final boolean bleeding;
        @Nullable private PlayerSound playing;
        @Nullable private SoundTrigger playingFor;

        private Channel(boolean bleeding) {
            this.bleeding = bleeding;
        }

        private void tick(Player player, PlayerHealthData health, boolean alive) {
            SoundTrigger wanted = null;
            for (SoundTrigger trigger : SoundTrigger.values()) {
                if (trigger.isMoment() || trigger.isBleeding() != bleeding) continue;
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
                if (Minecraft.getInstance().getSoundManager().isActive(playing) || playing.age++ < 40) return;
                finish();
            }
            if (playingFor != null && !ACTIVE.contains(playingFor)) finish();
            if (wanted != null && (playingFor == null || wanted.ordinal() < playingFor.ordinal())) start(wanted, true);
        }

        private void moment(SoundTrigger trigger) {
            if (playingFor == null || trigger.ordinal() < playingFor.ordinal()) start(trigger, false);
        }

        private void start(SoundTrigger trigger, boolean repeat) {
            Path file = SoundFiles.pick(trigger, RANDOM);
            if (file == null) return;
            finish();
            playing = new PlayerSound(file, repeat);
            playingFor = trigger;
            Minecraft.getInstance().getSoundManager().play(playing);
        }

        private void finish() {
            if (playing != null) playing.fadeOut();
            playing = null;
            playingFor = null;
        }
    }

    /** Plays on top of anything else: the player's own sound, or one of Minecraft's cave noises. */
    public static void brainFlash() {
        Path file = SoundFiles.pick(SoundTrigger.BRAIN_FLASH, RANDOM);
        Minecraft.getInstance().getSoundManager().play(file != null ? new PlayerSound(file, false)
                : SimpleSoundInstance.forUI(SoundEvents.AMBIENT_CAVE.value(), 0.8F + RANDOM.nextFloat() * 0.3F,
                        SoundConfig.VOLUME.get().floatValue()));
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

    static boolean isPlaying() {
        return MAIN.playing != null || BLEEDING.playing != null;
    }

    /** What is playing right now, for tests and troubleshooting. */
    @Nullable
    public static SoundTrigger current() {
        return MAIN.playingFor;
    }

    @Nullable
    public static SoundTrigger currentBleeding() {
        return BLEEDING.playingFor;
    }
}
