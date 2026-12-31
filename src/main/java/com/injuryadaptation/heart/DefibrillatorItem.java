package com.injuryadaptation.heart;

import com.injuryadaptation.client.DefibrillatorScreen;
import java.util.List;
import net.adinvas.prototype_pain.item.IMedicalMinigameUsable;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/** Use it on yourself or another player, or drag it onto a body in the health menu. Runs on redstone. */
public class DefibrillatorItem extends Item implements IMedicalMinigameUsable {
    public static final int CHARGES = 8;

    public DefibrillatorItem(Properties properties) {
        super(properties);
    }

    /** An empty one stays, waiting for redstone. */
    public static int charges(ItemStack stack) {
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    static void drain(ItemStack stack) {
        stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + 1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) recharge(level, player, stack);
        } else if (level.isClientSide) {
            open(player, hand);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
        if (!(entity instanceof Player target)) return InteractionResult.PASS;
        if (player.level().isClientSide) open(target, hand);
        return InteractionResult.SUCCESS;
    }

    private static void recharge(Level level, Player player, ItemStack stack) {
        int before = stack.getDamageValue();
        for (int slot = 0; slot < player.getInventory().getContainerSize() && stack.getDamageValue() > 0; slot++) {
            ItemStack dust = player.getInventory().getItem(slot);
            if (!dust.is(Items.REDSTONE)) continue;
            int used = Math.min(dust.getCount(), stack.getDamageValue());
            dust.shrink(used);
            stack.setDamageValue(stack.getDamageValue() - used);
        }
        boolean charged = stack.getDamageValue() < before;
        if (charged) level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.6F, 1.7F);
        player.displayClientMessage(charged || before == 0
                ? Component.translatable("message.injury_adaptation.defibrillator.charges", charges(stack), CHARGES)
                : Component.translatable("message.injury_adaptation.defibrillator.no_redstone"), true);
    }

    private static void open(Player target, InteractionHand hand) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DefibrillatorScreen.open(target, hand));
    }

    @Override
    public void openMinigameScreen(Player target, ItemStack stack, @Nullable Limb limb, InteractionHand hand) {
        open(target, hand);
    }

    // Too big for a medical bag.
    @Override
    public void openMinigameBagScreen(Player target, ItemStack stack, ItemStack bag, int slot, @Nullable Limb limb, InteractionHand hand) {}

    @Override
    public void useMinigameAction(float amount, Player target, @Nullable Limb limb) {}

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.injury_adaptation.defibrillator.charges", charges(stack), CHARGES).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.injury_adaptation.defibrillator.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.injury_adaptation.defibrillator.recharge").withStyle(ChatFormatting.GRAY));
    }
}
