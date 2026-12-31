package com.injuryadaptation.wounds;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.fnp.Ammo;
import com.injuryadaptation.prosthetic.Prosthetics;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Pulling a string takes two working arms, and frozen fingers don't bend. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID)
public final class Archery {
    private static final Limb[] ARMS = {Limb.LEFT_ARM, Limb.RIGHT_ARM, Limb.LEFT_HAND, Limb.RIGHT_HAND};
    private static final Limb[] HANDS = {Limb.LEFT_HAND, Limb.RIGHT_HAND};
    private static final float FROZEN_SOLID = 99.5F;
    private static final double LIMP_SHOT = 0.1;
    private static final Map<Player, Integer> SNAPPED = new WeakHashMap<>();

    private Archery() {}

    private static boolean hasString(ItemStack stack) {
        // Flint'N'Powder's guns are built on the same classes, but only need a trigger pulled.
        if (stack.isEmpty() || Ammo.MOD_ID.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()).getNamespace())) return false;
        UseAnim use = stack.getUseAnimation();
        return stack.getItem() instanceof ProjectileWeaponItem || use == UseAnim.BOW || use == UseAnim.CROSSBOW;
    }

    public static boolean canDraw(PlayerHealthData health) {
        Prosthetics.Holder body = (Prosthetics.Holder) health;
        for (Limb limb : ARMS) {
            if (!Prosthetics.covering(body, limb).isEmpty()) continue;
            if (health.isAmputated(limb) || health.getLimbFracture(limb) > 0) return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        // A loaded crossbow only needs its trigger pulled.
        if (!hasString(stack) || CrossbowItem.isCharged(stack) || event.getEntity().isCreative()) return;
        if (Wounds.health(event.getEntity()).map(Archery::canDraw).orElse(true)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.injury_adaptation.bow.broken"), true);
        }
    }

    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(arrow.getOwner() instanceof ServerPlayer player) || player.isCreative()
                || !hasString(player.getMainHandItem()) && !hasString(player.getOffhandItem())) return;
        PlayerHealthData health = Wounds.health(player).orElse(null);
        if (health == null) return;
        Limb frozen = null;
        for (Limb hand : HANDS) if (!health.isAmputated(hand) && Wounds.frostbite(health, hand) >= FROZEN_SOLID) frozen = hand;
        if (frozen == null) return;
        arrow.setDeltaMovement(arrow.getDeltaMovement().scale(LIMP_SHOT));
        arrow.setCritArrow(false);
        // Three arrows at once are still one pull.
        Integer last = SNAPPED.put(player, player.tickCount);
        if (last != null && last == player.tickCount) return;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 1.35F);
        health.setLimbMuscleHealth(frozen, Math.max(0, health.getLimbMuscleHealth(frozen) - 12));
        health.applyPain(frozen, 20);
        health.isReducedDirty = true;
        player.displayClientMessage(Component.translatable("message.injury_adaptation.bow.finger"), true);
    }
}
