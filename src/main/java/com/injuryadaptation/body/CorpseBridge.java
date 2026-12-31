package com.injuryadaptation.body;

import com.raiiiden.ragdollifiedpc.entity.CorpseEntity;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** The only class here that touches Ragdollified Player Corpses; loaded only when that is installed. */
final class CorpseBridge {
    private CorpseBridge() {}

    @Nullable
    static UUID owner(Entity entity) {
        return entity instanceof CorpseEntity corpse ? corpse.getOwnerUUID() : null;
    }

    static boolean isSkeleton(Entity entity) {
        return entity instanceof CorpseEntity corpse && corpse.isSkeletal();
    }
}
