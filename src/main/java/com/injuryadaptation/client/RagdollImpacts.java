package com.injuryadaptation.client;

import com.injuryadaptation.Network;
import com.injuryadaptation.wounds.Landing;
import com.raiiiden.ragdollified.api.RagdollCollision;
import com.raiiiden.ragdollified.api.RagdollifiedApi;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;

/** Tells the server which part of the player's own limp body hit the ground, and how fast. Loaded only with Ragdollified. */
public final class RagdollImpacts {
    /** Fastest hit of each part since the last tick. The physics may run on another thread. */
    private static final Map<Landing.Part, Float> HITS = new ConcurrentHashMap<>();

    private RagdollImpacts() {}

    public static void register() {
        RagdollifiedApi.addCollisionListener(RagdollImpacts::onCollision, Landing.HARMLESS);
    }

    private static void onCollision(RagdollCollision hit) {
        var player = Minecraft.getInstance().player;
        if (player == null || !hit.isTerrain() || hit.part() == null) return;
        boolean own = hit.entityId() == player.getId()
                || RagdollifiedApi.getPlayerUUID(hit.entityId()).filter(player.getUUID()::equals).isPresent();
        if (own && hit.part().index < Landing.Part.values().length) {
            HITS.merge(Landing.Part.values()[hit.part().index], (float) hit.impactSpeed(), Math::max);
        }
    }

    static void send() {
        if (HITS.isEmpty()) return;
        Map<Landing.Part, Float> now = new EnumMap<>(HITS);
        HITS.clear();
        // Hardest first: that part takes most of the fall.
        now.entrySet().stream().sorted((a, b) -> Float.compare(b.getValue(), a.getValue()))
                .forEach(entry -> Network.sendImpact(entry.getKey(), entry.getValue()));
    }
}
