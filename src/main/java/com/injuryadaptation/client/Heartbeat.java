package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.ModSounds;
import net.adinvas.prototype_pain.client.gui.HealthScreen;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** The player's own heart: when it beats, and whether they hear it outside the health menu. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class Heartbeat {
    private static float progress;
    private static int sinceBeat = 1000;
    private static float bpm;
    private static int beats;
    /** Smoothed fear stage, 0 to 4. */
    private static float fear;

    private Heartbeat() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        PlayerHealthData health = mc.player == null ? null : Wounds.health(mc.player).orElse(null);
        if (health == null) {
            fear = 0;
            progress = 0;
            sinceBeat = 1000;
            return;
        }
        if (ModList.get().isLoaded("ragdollified")) RagdollImpacts.send();
        Fear.Stage stage = mc.player.isAlive() ? Fear.stage(health) : Fear.Stage.CALM;
        fear = Mth.approach(fear, stage.ordinal(), 0.05F);
        boolean out = mc.player.isAlive() && PainBridge.isUnconscious(mc.player);
        sinceBeat++;
        if (hasStopped(mc.player, health)) {
            bpm = 0;
            progress = 0;
            return;
        }
        bpm = Mth.lerp(0.1F, bpm, health.getBPM());
        progress += bpm / 1200;
        if (progress < 1) return;
        progress -= Mth.floor(progress);
        sinceBeat = 0;
        beats++;
        // The health menu plays its own.
        if (mc.screen instanceof HealthScreen) return;
        float volume = Math.max(out ? 0.5F : 0, stage == Fear.Stage.CALM ? 0 : 0.12F + 0.2F * stage.ordinal());
        if (volume > 0) mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEART_BEAT.get(), 1 + (bpm - 70) / 200, volume));
    }

    /** Dead, out of blood, or the last moments of a brain without oxygen. Until death it can still be brought back. */
    private static boolean hasStopped(Player player, PlayerHealthData health) {
        return !player.isAlive() || health.getBPM() < 8 || health.getBrainHealth() < 15 && health.getOxygen() <= 4;
    }

    /** Counts up with every beat. */
    static int beats() {
        return beats;
    }

    static boolean isAboutToBeat() {
        return progress > 0.78F && progress < 0.92F;
    }

    /** 1 at the moment of a beat, falling to 0, with a weaker second thump. */
    static float pulse(float partialTick) {
        float t = sinceBeat + partialTick;
        float first = Math.max(0, 1 - t / 5);
        float second = t < 4 ? 0 : 0.55F * Math.max(0, 1 - (t - 4) / 5);
        return Math.max(first * first, second);
    }

    static float fear() {
        return fear;
    }
}
