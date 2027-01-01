package com.injuryadaptation.client;

import com.injuryadaptation.Crawl;
import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Press once to lie down, and again, or jump, to get up. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class CrawlKey {
    /** ParCool crawls with the same key already. */
    static final boolean NEEDED = !ModList.get().isLoaded("parcool");
    static final KeyMapping CRAWL = new KeyMapping("key.injury_adaptation.crawl", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.injury_adaptation");

    private static boolean jumped;

    private CrawlKey() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase != TickEvent.Phase.END || player == null || !NEEDED) return;
        boolean pressed = false;
        while (CRAWL.consumeClick()) pressed = true;
        boolean now = Crawl.wants(player);
        boolean jump = player.input != null && player.input.jumping;
        boolean gettingUp = now && (pressed || jump && !jumped || !Crawl.isPossible(player) || RopeClimbing.isClimbing() || LedgeHanging.isHanging(player));
        jumped = jump;
        if (gettingUp) {
            change(player, false);
        } else if (pressed && !RopeClimbing.isClimbing() && Crawl.isPossible(player) && !PainBridge.isUnconscious(player)) {
            change(player, true);
        }
    }

    private static void change(LocalPlayer player, boolean crawls) {
        Crawl.set(player, crawls);
        if (crawls) player.setPose(Pose.SWIMMING);
        Network.sendCrawl(crawls);
    }
}
