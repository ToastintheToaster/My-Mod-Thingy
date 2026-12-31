package com.injuryadaptation.client;

import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollifiedpc.client.CorpseDragBodies;

/** Which corpse a limp body stands in for. Touches Ragdollified Player Corpses, so it is only used when that is installed. */
final class CorpseBodies {
    static final int NONE = Integer.MIN_VALUE;

    private CorpseBodies() {}

    static int corpseOf(ClientRagdoll ragdoll) {
        for (int corpse : WoundSkin.bodies()) {
            if (!CorpseDragBodies.hasBody(corpse)) continue;
            int body = CorpseDragBodies.bodyIdOf(corpse);
            if (body == ragdoll.getId() || body == ragdoll.getOriginalEntityId()) return corpse;
        }
        return NONE;
    }
}
