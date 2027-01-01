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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** The player's own heart: when it beats, and whether they hear it outside the health menu. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class Heartbeat {
    static final Pulse PULSE = new Pulse();
    private static int sinceBeat = 1000;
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
            if (mc.player != null) PULSE.tick(mc.player, null);
            sinceBeat = 1000;
            return;
        }
        if (ModList.get().isLoaded("ragdollified")) {
            RagdollImpacts.send();
            Bleeding.tick();
        }
        Fear.Stage stage = mc.player.isAlive() ? Fear.stage(health) : Fear.Stage.CALM;
        fear = Mth.approach(fear, stage.ordinal(), 0.05F);
        boolean out = mc.player.isAlive() && PainBridge.isUnconscious(mc.player);
        sinceBeat++;
        if (!PULSE.tick(mc.player, health)) return;
        sinceBeat = 0;
        // The health menu plays its own.
        if (mc.screen instanceof HealthScreen) return;
        float volume = Math.max(out ? 0.5F : 0, stage == Fear.Stage.CALM ? 0 : 0.12F + 0.2F * stage.ordinal());
        if (volume > 0) mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEART_BEAT.get(), 1 + (PULSE.rate() - 70) / 200, volume * (1 - 0.6F * PULSE.fibrillation())));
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
