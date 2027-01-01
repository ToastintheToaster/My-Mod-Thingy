package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import com.injuryadaptation.look.Look;
import com.mojang.blaze3d.vertex.PoseStack;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientDetachedLimb;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollRenderer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** Draws wounds, blood and bandages over limp bodies and corpses, by having Ragdollified draw them once more with those on. */
public final class WoundedBodies {
    private static final Object NO_BLOOD = new Object();
    /** What dead players looked like. They wake up clean again, their old bodies don't. */
    private static final Map<ClientRagdoll, Look> DEAD = new WeakHashMap<>();
    private static final Map<ClientDetachedLimb, Look> LOOSE = new WeakHashMap<>();
    /** How each player looked when they last died. */
    private static final Map<UUID, Look> LAST = new HashMap<>();
    private static Object id;
    private static Look look;
    private static boolean dead;
    private static boolean drawing;

    private WoundedBodies() {}

    public static void beginRagdoll(ClientRagdoll ragdoll) {
        UUID owner = ragdoll.getPlayerUUID();
        id = owner;
        var world = Minecraft.getInstance().level;
        Player now = world == null || owner == null ? null : world.getPlayerByUUID(owner);
        // The last of what happened to them may arrive a moment after the body does.
        boolean fresh = ragdoll.getTicksExisted() < 40 && (now == null || !now.isAlive());
        look = fresh ? null : DEAD.get(ragdoll);
        if (look != null) {
            id = -1 - ragdoll.getId();
            dead = true;
            return;
        }
        // A corpse that is or was dragged around gets a new limp body, which isn't the player's own.
        int corpse = ModList.get().isLoaded("ragdollifiedpc") ? CorpseBodies.corpseOf(ragdoll) : CorpseBodies.NONE;
        if (corpse != CorpseBodies.NONE) {
            beginCorpse(corpse);
            return;
        }
        dead = false;
        look = WoundSkin.lookOf(owner);
        var level = Minecraft.getInstance().level;
        Player player = level == null || owner == null ? null : level.getPlayerByUUID(owner);
        if (look != null && (player == null || !player.isAlive())) {
            DEAD.put(ragdoll, look);
            id = -1 - ragdoll.getId();
            dead = true;
        }
    }

    /** Every tick, since nobody may be looking at the body before its owner is back on their feet. */
    @Nullable
    static Look watch(ClientRagdoll ragdoll) {
        var level = Minecraft.getInstance().level;
        UUID owner = ragdoll.getPlayerUUID();
        Player player = level == null || owner == null ? null : level.getPlayerByUUID(owner);
        Look known = WoundSkin.lookOf(owner);
        if (known != null && player != null && !player.isAlive() && ragdoll.getTicksExisted() < 40) {
            DEAD.put(ragdoll, known);
            LAST.put(owner, known);
        }
        Look dead = DEAD.get(ragdoll);
        if (dead != null || owner == null || !LAST.containsKey(owner)) return dead;
        // Ragdollified may swap the body for another one once its owner is back. Theirs would be where they are.
        var torso = ragdoll.getTorsoPosition();
        boolean elsewhere = player == null || player.isAlive() && player.distanceToSqr(torso.x, torso.y, torso.z) > 9;
        if (!elsewhere) return null;
        DEAD.put(ragdoll, LAST.get(owner));
        return LAST.get(owner);
    }

    public static void beginCorpse(int entityId) {
        id = entityId;
        dead = true;
        look = WoundSkin.lookOfBody(entityId);
    }

    public static void end() {
        look = null;
    }

    /** The skin for a part that was torn off, or null while it is being drawn with it. */
    @Nullable
    public static ResourceLocation beginLoose(ClientDetachedLimb limb) {
        if (drawing || !limb.isPlayer() || limb.getPlayerUUID() == null || !SoundConfig.SHOW_INJURIES.get()) return null;
        Look torn = LOOSE.computeIfAbsent(limb, any -> {
            Look known = WoundSkin.lookOf(limb.getPlayerUUID());
            return (known == null ? new Look(new byte[Look.SIZE]) : known).soaked();
        });
        ResourceLocation skin = WoundSkin.of("loose_" + (limb.getLimbId() & 0x7FFFFFFF), torn, limb.isPlayerSkinSlim(), true, true);
        drawing = skin != null;
        return skin;
    }

    public static void endLoose() {
        drawing = false;
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, int light, double distance, RagdollTransform[] parts, boolean slim, float value) {
        if (drawing || look == null || !SoundConfig.SHOW_INJURIES.get()) return;
        ResourceLocation wounds = WoundSkin.of(id, look, slim, dead);
        if (wounds == null) return;
        drawing = true;
        try {
            RenderType type = RenderType.entityTranslucent(wounds);
            ClientRagdollRenderer.renderPlayerBody(pose, any -> buffers.getBuffer(type), light, distance, parts[0], parts[1], parts[2], parts[3], parts[4], parts[5],
                    wounds, slim, null, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, null, value, NO_BLOOD, List.of());
        } finally {
            drawing = false;
        }
    }
}
