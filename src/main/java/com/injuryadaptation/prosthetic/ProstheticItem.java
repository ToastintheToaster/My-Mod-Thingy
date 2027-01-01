package com.injuryadaptation.prosthetic;

import java.util.List;
import java.util.function.Consumer;
import net.adinvas.prototype_pain.limbs.Limb;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.Tags;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** One item per tier; each fits any missing arm, hand, leg or foot. */
public class ProstheticItem extends Item {
    private static final String WOOD_TAG = "Wood";

    private static final String CONDITION_TAG = "Condition";
    /** In percent. Above this nobody can see a crack. */
    public static final float WHOLE = 99.5F;

    private final ProstheticTier tier;

    public ProstheticItem(ProstheticTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public ProstheticTier tier() {
        return tier;
    }

    /** 100 is as new, and at 0 it falls apart. */
    public static float condition(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(CONDITION_TAG) ? Mth.clamp(stack.getTag().getFloat(CONDITION_TAG), 0, 100) : 100;
    }

    public static void setCondition(ItemStack stack, float condition) {
        if (condition >= 100) {
            stack.removeTagKey(CONDITION_TAG);
        } else {
            stack.getOrCreateTag().putFloat(CONDITION_TAG, Math.max(0, condition));
        }
    }

    /** What it does in place of a real limb's muscle. */
    public static float strength(ItemStack stack) {
        return ((ProstheticItem) stack.getItem()).tier.strength() * condition(stack) / 100;
    }

    /** 0 to 9 like a block being mined, or -1. */
    public static int cracks(ItemStack stack) {
        float condition = condition(stack);
        return condition >= WHOLE ? -1 : Mth.clamp((int) ((100 - condition) / 10), 0, 9);
    }

    public boolean isRepairedWith(ItemStack material) {
        return switch (tier) {
            case WOOD -> material.is(ItemTags.PLANKS);
            case IRON -> material.is(Tags.Items.INGOTS_IRON);
            case NETHERITE -> material.is(Tags.Items.INGOTS_NETHERITE);
        };
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return condition(stack) < WHOLE;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.max(1, Math.round(13 * condition(stack) / 100));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(condition(stack) / 300, 1, 1);
    }

    public static void setWood(ItemStack stack, Block planks) {
        stack.getOrCreateTag().putString(WOOD_TAG, ForgeRegistries.BLOCKS.getKey(planks).toString());
    }

    /** The block this prosthetic is made of, which is also its texture. */
    public Block material(ItemStack stack) {
        return switch (tier) {
            case IRON -> Blocks.IRON_BLOCK;
            case NETHERITE -> Blocks.NETHERITE_BLOCK;
            case WOOD -> {
                ResourceLocation id = stack.hasTag() ? ResourceLocation.tryParse(stack.getTag().getString(WOOD_TAG)) : null;
                Block block = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
                yield block == null || block == Blocks.AIR ? Blocks.OAK_PLANKS : block;
            }
        };
    }

    /** Right-click fits it to your first missing limb. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && condition(stack) < WHOLE) {
            if (level.isClientSide) {
                if (Prosthetics.findMaterial(player, stack).isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.injury_adaptation.repair.material." + tier.name().toLowerCase(java.util.Locale.ROOT)), true);
                } else {
                    net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.injuryadaptation.client.RepairScreen.open(player, null, hand));
                }
            }
            return InteractionResultHolder.success(stack);
        }
        for (Limb limb : Prosthetics.SLOTS) {
            if (Prosthetics.canFit(player, limb)) {
                if (!level.isClientSide) Prosthetics.fit(player, limb, stack.split(1));
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (tier == ProstheticTier.WOOD) {
            lines.add(material(stack).getName().withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("tooltip.injury_adaptation.prosthetic.strength", Math.round(strength(stack)))
                .withStyle(ChatFormatting.GRAY));
        if (condition(stack) < WHOLE) {
            lines.add(Component.translatable("tooltip.injury_adaptation.prosthetic.condition", Math.max(1, Math.round(condition(stack)))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.injury_adaptation.prosthetic.repair." + tier.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.DARK_GRAY));
        }
        lines.add(Component.translatable("tooltip.injury_adaptation.prosthetic.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.injuryadaptation.client.ProstheticItemRenderer.EXTENSION);
    }
}
