package com.injuryadaptation.rope;

import com.injuryadaptation.Registry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Throw it to hook it somewhere, or sneak to let it down over an edge. Use it on a hanging rope to make that longer. */
public class RopeItem extends Item {
    public static final int USES = 12;
    /** Blocks of rope each use adds, and how far the hook flies. */
    public static final int LONGEST = 16;

    public RopeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        player.getCooldowns().addCooldown(this, 10);
        RopeEntity aimed = Ropes.aimedAt(player);
        if (aimed != null && player.isShiftKeyDown()) {
            giveBack(player, aimed.pieces());
            aimed.discard();
            sound(level, player, 0.8F);
            return InteractionResultHolder.success(stack);
        }
        if (aimed != null) {
            float more = Ropes.roomToExtend(aimed);
            if (more < 0.5F) {
                player.displayClientMessage(Component.translatable("message.injury_adaptation.rope.long"), true);
                return InteractionResultHolder.fail(stack);
            }
            aimed.extend(more);
            spend(stack, player, hand);
            sound(level, player, 1.1F);
            return InteractionResultHolder.success(stack);
        }
        if (player.isShiftKeyDown()) {
            if (!Ropes.letDown(player)) {
                player.displayClientMessage(Component.translatable("message.injury_adaptation.rope.no_edge"), true);
                return InteractionResultHolder.fail(stack);
            }
            spend(stack, player, hand);
            sound(level, player, 1);
            return InteractionResultHolder.success(stack);
        }
        ThrownRope rope = new ThrownRope(player);
        rope.setItem(stack);
        rope.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.5F, 0.3F);
        level.addFreshEntity(rope);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.7F, 0.7F);
        spend(stack, player, hand);
        return InteractionResultHolder.success(stack);
    }

    private static void sound(Level level, Player player, float pitch) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1, pitch);
    }

    private static void spend(ItemStack stack, Player player, InteractionHand hand) {
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
    }

    static void giveBack(Player player, int uses) {
        if (player.isCreative()) return;
        for (int i = 0; i < player.getInventory().getContainerSize() && uses > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(Registry.ROPE.get())) continue;
            int back = Math.min(uses, stack.getDamageValue());
            stack.setDamageValue(stack.getDamageValue() - back);
            uses -= back;
        }
        while (uses > 0) {
            ItemStack stack = new ItemStack(Registry.ROPE.get());
            int back = Math.min(uses, USES);
            stack.setDamageValue(USES - back);
            player.getInventory().placeItemBackInInventory(stack);
            uses -= back;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (String line : new String[] {"throw", "sneak", "extend", "climb"}) {
            lines.add(Component.translatable("tooltip.injury_adaptation.rope." + line).withStyle(ChatFormatting.GRAY));
        }
    }
}
