package com.injuryadaptation.compat;

import com.raiiiden.ragdollifiedreactions.Trigger;
import com.raiiiden.ragdollifiedreactions.config.ReactionsConfig;
import com.raiiiden.ragdollifiedreactions.server.ServerRagdolls;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The only class that touches Ragdollified Reactions; loaded only when it is installed. */
final class ReactionsBridge {
    private ReactionsBridge() {}

    static boolean isRagdolled(ServerPlayer player) {
        return ServerRagdolls.isRagdolled(player);
    }

    /** "Manual" ragdolls have no time limit of their own, so Injury Adaptation decides when to get up. */
    static void start(ServerPlayer player, Vec3 launch) {
        boolean manual = (Boolean) ReactionsConfig.ALLOW_MANUAL.get();
        ServerRagdolls.requestStart(player, manual ? Trigger.MANUAL : Trigger.HEAVY_HIT, launch);
    }

    static void stop(ServerPlayer player) {
        ServerRagdolls.requestStop(player);
    }
}
