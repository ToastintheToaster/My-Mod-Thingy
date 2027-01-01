package com.deeperslate.client;

import com.deeperslate.Deeperslate;
import com.deeperslate.Network;
import com.deeperslate.hazard.Hush;
import com.deeperslate.monster.Reacher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What the Hush is like from inside: a low hum instead of the cave's sounds, darkness closing in, and a line that shows your own noise. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID, value = Dist.CLIENT)
public final class HushEffects {
    private static final int BARS = 31;
    private static int age = -1;
    private static int length;
    private static float noise;
    private static float shownNoise;
    private static float strength;
    private static Hum hum;
    private static final int FACES_FOR = 1200;
    private static long heldSince;
    private static long lastFrame;
    private static float facing;
    private static boolean wasJumping;

    private HushEffects() {}

    public static void update(int newAge, int newLength, float newNoise) {
        // Everyone gets these all the time, so only what really changes is taken over.
        age = newAge;
        length = newLength;
        noise = newNoise;
    }

    static float darkness() {
        return strength <= 0 ? 0 : strength * strength;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level == null || mc.player == null) {
            age = -1;
            strength = 0;
            return;
        }
        if (age >= 0) age++;
        strength = Mth.approach(strength, Hush.curve(age, length), 0.02F);
        shownNoise = Mth.lerp(0.25F, shownNoise, age < 0 ? 0 : noise);
        if (strength > 0.05F && (hum == null || hum.isStopped() || !mc.getSoundManager().isActive(hum) && mc.player.tickCount % 40 == 0)) {
            hum = new Hum();
            mc.getSoundManager().play(hum);
        }
        struggle(mc);
    }

    /**
     * It pulls its prey up to its face. After that first moment the player can look around again, but still turns along with it.
     * This happens in every frame, like turning with the mouse, since Prototype: Pain undoes what turns the player in a tick.
     */
    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START || mc.isPaused()) return;
        if (mc.player == null || !(mc.player.getVehicle() instanceof Reacher reacher)) {
            heldSince = 0;
            return;
        }
        long now = net.minecraft.Util.getMillis();
        float body = Mth.rotLerp(event.renderTickTime, reacher.yBodyRotO, reacher.yBodyRot);
        if (heldSince == 0) {
            heldSince = lastFrame = now;
            facing = body;
        }
        float yaw = Mth.wrapDegrees(body - facing);
        float pitch = 0;
        facing = body;
        if (now - heldSince < FACES_FOR) {
            float part = 1 - (float) Math.exp(-(now - lastFrame) / 110.0);
            Vec3 to = reacher.centre().subtract(mc.player.getEyePosition());
            float goal = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            yaw += Mth.wrapDegrees(goal - mc.player.getYRot() - yaw) * part;
            pitch = ((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) * 0.6F - mc.player.getXRot()) * part;
        }
        lastFrame = now;
        mc.player.turn(yaw / 0.15, pitch / 0.15);
    }

    /** Every new press of the jump key counts while a Reacher holds the player. */
    private static void struggle(Minecraft mc) {
        boolean jumping = mc.options.keyJump.isDown();
        if (jumping && !wasJumping && mc.player.getVehicle() instanceof Reacher) Network.struggle();
        wasJumping = jumping;
    }

    /** The cave falls silent. What the player and the monsters do can still be heard, all the clearer. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (strength < 0.6F || event.getSound() == null) return;
        SoundSource source = event.getSound().getSource();
        if (event.getSound() != hum && (source == SoundSource.AMBIENT || source == SoundSource.MUSIC || source == SoundSource.WEATHER || source == SoundSource.NEUTRAL)) event.setSound(null);
    }

    /** A line above the hotbar that trembles more the louder the player gets, red when it is about to be heard. */
    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (strength < 0.3F || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int middle = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 68;
        float loud = Mth.clamp(shownNoise / Hush.LOUD, 0, 1);
        int alpha = (int) (Mth.clamp((strength - 0.3F) / 0.4F, 0, 1) * (110 + 130 * loud));
        int color = loud > 0.75F ? 0xE03A30 : loud > 0.45F ? 0xE8C06A : 0xD8DEE6;
        long time = net.minecraft.Util.getMillis() / 55;
        for (int i = 0; i < BARS; i++) {
            float side = 1 - Math.abs(i - BARS / 2) / (BARS / 2.0F + 1);
            float shake = (Mth.murmurHash3Mixer((int) (time * 57 + i)) & 255) / 255.0F;
            int high = Math.round(loud * 9 * side * (0.35F + 0.65F * shake));
            int x = middle + (i - BARS / 2) * 3 - 1;
            graphics.fill(x, y - high, x + 2, y + high + 1, alpha << 24 | color);
        }
    }

    private static final class Hum extends AbstractTickableSoundInstance {
        Hum() {
            super(Deeperslate.HUSH.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (strength <= 0) stop();
            volume = Mth.clamp(strength, 0, 1) * 0.8F;
        }
    }
}
