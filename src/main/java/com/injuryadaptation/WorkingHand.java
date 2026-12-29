package com.injuryadaptation;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * While switched, the game's "main hand" means the offhand slot and the opposite arm.
 * Items never move between slots; only the lookup changes.
 */
public final class WorkingHand {
    private static final String TAG = "InjuryAdaptationHandSwitched";

    /** Implemented on Player by PlayerMixin. */
    public interface Holder {
        boolean injuryAdaptation$isSwitched();

        void injuryAdaptation$setSwitched(boolean switched);

        boolean injuryAdaptation$isHanging();

        void injuryAdaptation$setHanging(boolean hanging);
    }

    /** Client only: true while the hotbar draws, so it shows the real slots. */
    public static boolean drawingHotbar;

    public static boolean isSwitched(Player player) {
        return ((Holder) player).injuryAdaptation$isSwitched();
    }

    public static void setLocal(Player player, boolean switched) {
        ((Holder) player).injuryAdaptation$setSwitched(switched);
    }

    public static boolean flipsArm(Player player) {
        return isSwitched(player) && !(drawingHotbar && player.isLocalPlayer());
    }

    /**
     * Other players seen by a client are excluded: the server sends their equipment
     * already remapped, so remapping again would undo it.
     */
    public static boolean remapsSlots(Player player) {
        return flipsArm(player) && (!player.level().isClientSide || player.isLocalPlayer());
    }

    public static EquipmentSlot remap(Player player, EquipmentSlot slot) {
        if (slot == EquipmentSlot.MAINHAND && remapsSlots(player)) return EquipmentSlot.OFFHAND;
        if (slot == EquipmentSlot.OFFHAND && remapsSlots(player)) return EquipmentSlot.MAINHAND;
        return slot;
    }

    /** Server side. */
    public static void set(ServerPlayer player, boolean switched) {
        player.stopUsingItem();
        setLocal(player, switched);
        player.getPersistentData().putBoolean(TAG, switched);
        Network.sendHandToAll(player);
        player.displayClientMessage(Component.translatable(switched
                ? "message.injury_adaptation.hand.offhand"
                : "message.injury_adaptation.hand.hotbar"), true);
    }

    public static void load(ServerPlayer player) {
        setLocal(player, player.getPersistentData().getBoolean(TAG));
    }

    public static void copy(Player from, Player to) {
        boolean switched = from.getPersistentData().getBoolean(TAG);
        to.getPersistentData().putBoolean(TAG, switched);
        setLocal(to, switched);
    }

    private WorkingHand() {}
}
