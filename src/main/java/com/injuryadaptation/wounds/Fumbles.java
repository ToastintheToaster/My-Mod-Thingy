package com.injuryadaptation.wounds;

import com.injuryadaptation.Config;
import com.injuryadaptation.PainBridge;
import java.util.Map;
import java.util.WeakHashMap;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Hard landings can knock things out of the player's hands. */
public final class Fumbles {
    private static final float HARMLESS = 2.0F;
    private static final float TOO_HARD = 7.0F;
    private static final int ONE_FALL = 20;
    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();

    private Fumbles() {}

    public static float chance(float force, float armCondition) {
        if (force < HARMLESS) return 0;
        float weak = (1 - armCondition) * Math.min(1, force / 5) * 0.9F;
        float hard = force < TOO_HARD ? 0 : 0.35F + (force - TOO_HARD) * 0.05F;
        return Mth.clamp(weak + hard, 0, 0.95F);
    }

    public static void onHardFall(ServerPlayer player, float force) {
        if (!Config.FALLS_DROP_ITEMS.get() || force < HARMLESS || player.isCreative() || player.isSpectator()) return;
        Integer last = LAST.get(player);
        if (last != null && player.tickCount >= last && player.tickCount - last < ONE_FALL) return;
        LAST.put(player, player.tickCount);
        // The real slots: which hand works doesn't change which one holds what.
        HumanoidArm main = com.injuryadaptation.WorkingHand.isSwitched(player) ? player.getMainArm().getOpposite() : player.getMainArm();
        Inventory inventory = player.getInventory();
        letGo(player, main, force, inventory.items, inventory.selected);
        letGo(player, main.getOpposite(), force, inventory.offhand, 0);
    }

    private static void letGo(ServerPlayer player, HumanoidArm side, float force, NonNullList<ItemStack> slots, int slot) {
        if (slots.get(slot).isEmpty() || player.getRandom().nextFloat() >= chance(force, condition(player, side))) return;
        ItemStack stack = slots.get(slot);
        slots.set(slot, ItemStack.EMPTY);
        player.stopUsingItem();
        ItemEntity item = player.drop(stack, false, true);
        if (item == null) return;
        // Skids away, so that the player doesn't pick it up again while lying there.
        double way = player.getRandom().nextDouble() * Math.PI * 2;
        double speed = 0.18 + Math.min(0.2, force * 0.012);
        item.setDeltaMovement(Math.cos(way) * speed, 0.22, Math.sin(way) * speed);
        item.setPickUpDelay(60);
    }

    private static float condition(ServerPlayer player, HumanoidArm side) {
        boolean left = side == HumanoidArm.LEFT;
        return Math.min(PainBridge.condition(player, left ? Limb.LEFT_HAND : Limb.RIGHT_HAND),
                PainBridge.condition(player, left ? Limb.LEFT_ARM : Limb.RIGHT_ARM));
    }
}
