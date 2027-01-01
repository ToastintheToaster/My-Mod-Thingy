package com.injuryadaptation.wounds;

import java.util.ArrayList;
import java.util.List;
import net.adinvas.prototype_pain.ModSounds;
import net.adinvas.prototype_pain.limbs.Limb;
import net.adinvas.prototype_pain.limbs.PlayerHealthData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Eats rotten flesh and makes one missing eye or jaw out of it. It isn't gentle. */
public class FacialReconstructorItem extends Item {
    public static final int NEEDS = 16;
    private static final String FLESH = "Flesh";
    private static final int TAKES = 50;
    private static final float HURTS = 45;

    public FacialReconstructorItem(Properties properties) {
        super(properties);
    }

    public static int flesh(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getInt(FLESH), 0, NEEDS) : 0;
    }

    public static void setFlesh(ItemStack stack, int flesh) {
        stack.getOrCreateTag().putInt(FLESH, flesh);
    }

    private static int feed(ItemStack stack, ItemStack meat) {
        int eats = meat.is(Items.ROTTEN_FLESH) ? Math.min(NEEDS - flesh(stack), meat.getCount()) : 0;
        if (eats <= 0) return 0;
        setFlesh(stack, flesh(stack) + eats);
        meat.shrink(eats);
        return eats;
    }

    private static boolean isMissingAnything(PlayerHealthData health) {
        return health.isLeftEyeBlind() || health.isRightEyeBlind() || health.isMouthRemoved();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (flesh(stack) < NEEDS) {
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            int eaten = 0;
            for (int slot = 0; slot < player.getInventory().getContainerSize() && flesh(stack) < NEEDS; slot++) eaten += feed(stack, player.getInventory().getItem(slot));
            if (eaten > 0) level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT, player.getSoundSource(), 0.9F, 0.6F);
            player.displayClientMessage(Component.translatable(eaten > 0 ? "message.injury_adaptation.reconstructor.fed"
                    : "message.injury_adaptation.reconstructor.hungry", flesh(stack), NEEDS), true);
            return InteractionResultHolder.success(stack);
        }
        if (!Wounds.health(player).map(FacialReconstructorItem::isMissingAnything).orElse(false)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.injury_adaptation.reconstructor.whole"), true);
            return InteractionResultHolder.pass(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity entity, InteractionHand hand) {
        if (!(entity instanceof Player patient) || flesh(stack) < NEEDS) return InteractionResult.PASS;
        if (!Wounds.health(patient).map(FacialReconstructorItem::isMissingAnything).orElse(false)) return InteractionResult.PASS;
        // Creative players are handed a copy here.
        if (!player.level().isClientSide && rebuild(patient)) setFlesh(player.getItemInHand(hand), 0);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide && user instanceof Player player && flesh(stack) >= NEEDS && rebuild(player)) setFlesh(stack, 0);
        return stack;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!level.isClientSide && left % 8 == 0) level.playSound(null, user.blockPosition(), SoundEvents.GENERIC_EAT, user.getSoundSource(), 0.5F, 0.5F + user.getRandom().nextFloat() * 0.3F);
    }

    private static boolean rebuild(Player patient) {
        PlayerHealthData health = Wounds.health(patient).orElse(null);
        if (health == null) return false;
        List<String> missing = new ArrayList<>();
        if (health.isLeftEyeBlind()) missing.add("left_eye");
        if (health.isRightEyeBlind()) missing.add("right_eye");
        if (health.isMouthRemoved()) missing.add("jaw");
        if (missing.isEmpty()) return false;
        String part = missing.get(patient.getRandom().nextInt(missing.size()));
        switch (part) {
            case "left_eye" -> health.setLeftEyeBlind(false);
            case "right_eye" -> health.setRightEyeBlind(false);
            default -> health.setMouthRemoved(false);
        }
        health.applyPain(Limb.HEAD, HURTS);
        health.isReducedDirty = true;
        patient.level().playSound(null, patient.blockPosition(), ModSounds.AMPUTATION.get(), patient.getSoundSource(), 0.7F, 1.35F);
        patient.level().playSound(null, patient.blockPosition(), SoundEvents.PLAYER_HURT, patient.getSoundSource(), 1, 1);
        patient.displayClientMessage(Component.translatable("message.injury_adaptation.reconstructor." + part), true);
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return TAKES;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.TOOT_HORN;
    }

    // Like a bundle: click it with rotten flesh, or the flesh with it.
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        return action == ClickAction.SECONDARY && slot.allowModification(player) && chew(feed(stack, other), player);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        return action == ClickAction.SECONDARY && slot.allowModification(player) && chew(feed(stack, slot.getItem()), player);
    }

    private static boolean chew(int eaten, Player player) {
        if (eaten > 0) player.playSound(SoundEvents.GENERIC_EAT, 0.7F, 0.6F);
        return eaten > 0;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return flesh(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * flesh(stack) / NEEDS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return flesh(stack) < NEEDS ? 0xB0463C : 0x7BD66B;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.injury_adaptation.reconstructor.flesh", flesh(stack), NEEDS).withStyle(ChatFormatting.RED));
        lines.add(Component.translatable(flesh(stack) < NEEDS ? "tooltip.injury_adaptation.reconstructor.feed" : "tooltip.injury_adaptation.reconstructor.use").withStyle(ChatFormatting.GRAY));
    }
}
