package com.injuryadaptation;

import com.injuryadaptation.burnt.BurntSmoke;
import com.injuryadaptation.compat.CaveGas;
import com.injuryadaptation.compat.JawTraps;
import com.injuryadaptation.compat.Mauling;
import com.injuryadaptation.compat.Ragdolls;
import com.injuryadaptation.body.Bodies;
import com.injuryadaptation.heart.Shocks;
import com.injuryadaptation.mind.Adrenaline;
import com.injuryadaptation.mind.Fear;
import com.injuryadaptation.look.Looks;
import com.injuryadaptation.prosthetic.Prosthetics;
import com.injuryadaptation.rope.Ropes;
import com.injuryadaptation.temperature.Insulation;
import com.injuryadaptation.wounds.BoneSnap;
import com.injuryadaptation.wounds.BrainEpisodes;
import com.injuryadaptation.wounds.Fumbles;
import com.injuryadaptation.wounds.HeadBlow;
import com.injuryadaptation.wounds.Landing;
import com.injuryadaptation.wounds.Wounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.ThermalArmorHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID)
public final class CommonEvents {
    private static final Limb[] FREEZING_LIMBS = {Limb.LEFT_HAND, Limb.RIGHT_HAND, Limb.LEFT_FOOT, Limb.RIGHT_FOOT};

    // Low priority so the penalty applies on top of other mods' speed changes.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        event.setNewSpeed(event.getNewSpeed() * ArmHealth.miningMultiplier(event.getEntity()));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WorkingHand.load(player);
            giveBandage(player);
            Network.sendHandToAll(player);
        }
    }

    /** Once for every player, and not again after dying. */
    private static void giveBandage(ServerPlayer player) {
        net.minecraft.nbt.CompoundTag kept = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (!Config.STARTER_BANDAGE.get() || kept.getBoolean("InjuryAdaptationBandage")) return;
        kept.putBoolean("InjuryAdaptationBandage", true);
        player.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, kept);
        player.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(net.adinvas.prototype_pain.item.ModItems.Dressing.get()));
    }

    // The client rebuilds its player on respawn and dimension change, so it has to be told again.
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Network.sendHandToAll(player);
            if (!event.isEndConquered()) Looks.reset(player);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Network.sendHandToAll(player);
    }

    /** Survives returning from the End; resets on death. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) return;
        WorkingHand.copy(event.getOriginal(), event.getEntity());
        // The old player's data is switched off by now; turn it on briefly to read it.
        event.getOriginal().reviveCaps();
        Prosthetics.data(event.getOriginal()).ifPresent(old -> old.injuryAdaptation$prosthetics().forEach((limb, stack) -> {
            if (Prosthetics.canFit(event.getEntity(), limb)) {
                Prosthetics.fit(event.getEntity(), limb, stack.copy());
            } else if (Prosthetics.covering(event.getEntity(), limb).isEmpty()) {
                event.getEntity().getInventory().placeItemBackInInventory(stack.copy());
            }
        }));
        event.getOriginal().invalidateCaps();
    }

    /** Puts prosthetics in the inventory just before it drops (or is kept). */
    // Before anything about the body changes.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Bodies.onDeath(player, event.getSource());
    }

    @SubscribeEvent
    public static void onAppear(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) Bodies.onAppear(event.getEntity(), event.loadedFromDisk());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (Limb limb : Prosthetics.SLOTS) Prosthetics.remove(player, limb);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.isAlive() && player.tickCount % 10 == 0) {
            Prosthetics.returnLoose(player);
            BurntSmoke.update(player);
            CaveGas.update(player);
        }
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            BrainEpisodes.tick(player);
            Ragdolls.tick(player);
            Ropes.tick(player);
            Shocks.tick(player);
            Landing.tick(player);
            BoneSnap.tick(player);
            Looks.tick(player);
            Adrenaline.tick(player);
            Mauling.tick(player);
            if (player.tickCount % 20 == 0 && player.isAlive()) Fear.tick(player);
        }
    }

    /** Before armor and other mods change the amount. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Ragdolls.onHurt(player, event.getSource(), event.getAmount());
        if (event.getSource().is(DamageTypeTags.IS_FALL)) Fumbles.onHardFall(player, event.getAmount());
        Ropes.onHurt(player, event.getAmount());
        Adrenaline.onHurt(player, event.getSource(), event.getAmount());
        if (event.getSource().is(DamageTypeTags.DAMAGES_HELMET)) event.setAmount(HeadBlow.hit(player, event.getAmount()));
        if (event.getSource().is(DamageTypeTags.IS_FREEZING)) {
            Wounds.health(player).ifPresent(health -> {
                if (!Wounds.isFreezing(health)) return;
                for (Limb limb : FREEZING_LIMBS) Wounds.addFrostbite(health, limb, event.getAmount() * 3);
            });
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Ragdolls.forget(event.getEntity());
        BrainEpisodes.forget(event.getEntity());
        Adrenaline.forget(event.getEntity());
        Looks.forget(event.getEntity());
        Shocks.stop(event.getEntity());
    }

    /** ParCool cancels falls that end in a roll. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Landing.onLanded(player);
    }

    /** Smoke already takes the player's oxygen, so BURNT's own choking damage would count it twice. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && JawTraps.bite(player, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer && event.getSource().is(BurntSmoke.SMOKE_DAMAGE)
                && Config.SMOKE_BLOCKS_BREATHING.get()) {
            event.setCanceled(true);
        }
        // A limp body hitting a wall is already counted by the part that hit it.
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(DamageTypes.FLY_INTO_WALL)
                && Config.LIMB_FALLS.get() && Ragdolls.wasLimp(player)) {
            event.setCanceled(true);
        }
    }

    /** Tags and recipes decide what is insulating, so work it out again when they load. */
    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        Insulation.clear();
        ThermalArmorHandler.clearCache();
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Player target && event.getEntity() instanceof ServerPlayer watcher) {
            Network.sendHandTo(watcher, target);
        }
        if (event.getEntity() instanceof ServerPlayer watcher) Bodies.onSeen(watcher, event.getTarget());
    }

    @SubscribeEvent
    public static void onWatchChunk(ChunkWatchEvent.Watch event) {
        MiningProgress.sendChunk(event.getLevel(), event.getPos(), event.getPlayer());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) MiningProgress.remove(level, event.getPos());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) MiningProgress.remove(level, event.getPos());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level
                && level.getGameTime() % 20 == 0) {
            MiningProgress.cleanUp(level);
        }
    }

    private CommonEvents() {}
}
