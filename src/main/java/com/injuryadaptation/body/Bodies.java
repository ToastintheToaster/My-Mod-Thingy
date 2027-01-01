package com.injuryadaptation.body;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.heart.Heart;
import com.injuryadaptation.look.Look;
import com.injuryadaptation.look.Looks;
import com.injuryadaptation.mind.Mind;
import com.injuryadaptation.wounds.Wounds;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** What was wrong with someone when they died, kept with the corpse that Ragdollified Player Corpses leaves. Server side. */
public final class Bodies {
    private static final String TAG = "InjuryAdaptationBody";
    public static final double REACH = 4;
    /** Until their corpse appears, which is once the ragdoll lies still. */
    private static final Map<UUID, CompoundTag> RECENT = new HashMap<>();

    private Bodies() {}

    /** Whose body this is, or null for anything else. */
    @Nullable
    public static UUID owner(Entity entity) {
        return ModList.get().isLoaded("ragdollifiedpc") ? CorpseBridge.owner(entity) : null;
    }

    public static boolean isSkeleton(Entity entity) {
        return ModList.get().isLoaded("ragdollifiedpc") && CorpseBridge.isSkeleton(entity);
    }

    public static void onDeath(ServerPlayer player, DamageSource source) {
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        Look look = Looks.atDeath(player, health);
        PlayerHealthData body = new PlayerHealthData();
        body.deserializeNBT(health.serializeNBT(new CompoundTag()));
        // Dead is dead: nothing beats, breathes, hurts or thinks any more.
        body.setBrainHealth(0);
        body.setContiousness(0);
        body.setOxygen(0);
        body.setAdrenaline(0);
        body.setBPM(0);
        Heart.setFibrillation(body, 1);
        ((Mind) body).injuryAdaptation$setFear(0);

        CompoundTag state = body.serializeNBT(new CompoundTag());
        numb(state);
        CompoundTag record = new CompoundTag();
        record.put("Health", state);
        record.putByteArray("Look", look.values());
        record.putString("Name", player.getScoreboardName());
        record.putLong("Time", player.level().getGameTime());
        record.putString("Cause", Component.Serializer.toJson(source.getLocalizedDeathMessage(player)));
        RECENT.put(player.getUUID(), record);
    }

    /** Prototype: Pain works pain out from the wounds, so it can only be taken away here. */
    private static void numb(Tag tag) {
        if (tag instanceof ListTag list) list.forEach(Bodies::numb);
        if (!(tag instanceof CompoundTag compound)) return;
        for (String key : Set.copyOf(compound.getAllKeys())) {
            if (key.endsWith("Pain") && compound.contains(key, Tag.TAG_ANY_NUMERIC)) compound.putDouble(key, 0);
            else numb(compound.get(key));
        }
    }

    public static void onAppear(Entity entity, boolean fromDisk) {
        UUID owner = fromDisk ? null : owner(entity);
        CompoundTag record = owner == null ? null : RECENT.get(owner);
        if (record != null && !entity.getPersistentData().contains(TAG)) entity.getPersistentData().put(TAG, record.copy());
    }

    public static void onSeen(ServerPlayer watcher, Entity entity) {
        if (owner(entity) == null || !entity.getPersistentData().contains(TAG)) return;
        byte[] look = entity.getPersistentData().getCompound(TAG).getByteArray("Look");
        Look known = Look.of(look);
        if (known != null) Network.sendBodyLook(watcher, entity.getId(), known);
    }

    public static void check(ServerPlayer player, @Nullable Entity entity) {
        if (entity == null || player.isSpectator() || PainBridge.isUnconscious(player) || entity.distanceToSqr(player) > REACH * REACH) return;
        UUID owner = owner(entity);
        if (owner == null) return;
        if (isSkeleton(entity) || !entity.getPersistentData().contains(TAG)) {
            player.displayClientMessage(Component.translatable("message.injury_adaptation.body." + (isSkeleton(entity) ? "skeleton" : "unknown")), true);
            return;
        }
        CompoundTag record = entity.getPersistentData().getCompound(TAG).copy();
        record.remove("Look");
        record.putUUID("Owner", owner);
        record.putLong("Age", player.level().getGameTime() - record.getLong("Time"));
        Network.sendBody(player, entity.getId(), record);
    }
}
