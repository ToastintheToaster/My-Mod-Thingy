package com.deeperslate.hazard;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.registries.ForgeRegistries;

/** Can't be mined: it takes a few critical hits with an axe, and then spills some of Prototype: Pain's supplies. */
public class CrateBlock extends Block {
    public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 3);
    private static final String PAIN = "prototype_pain";

    /** How often something turns up compared with the rest, and at most how many at once. */
    private record Find(String item, int weight, int most) {}

    private static final List<Find> SUPPLIES = List.of(
            new Find("dressing", 12, 2), new Find("ripped_dressing", 8, 2), new Find("medical_gauze", 10, 2), new Find("plastic_dressing", 6, 1),
            new Find("sterilized_dressing", 6, 1), new Find("alganate_dressing", 4, 1), new Find("band_aids", 8, 1), new Find("old_rag", 6, 2),
            new Find("bruise_kit", 6, 1), new Find("splint", 8, 1), new Find("tourniquet", 8, 1), new Find("tweezers", 4, 1),
            new Find("medical_suture", 5, 1), new Find("heat_pack", 12, 1), new Find("ice_pack", 3, 1), new Find("relief_cream", 5, 1),
            new Find("aid_gel", 4, 1), new Find("painkillers", 9, 1), new Find("antibiotics", 5, 1), new Find("antiseptic", 6, 1),
            new Find("alcohol", 5, 1), new Find("saline", 7, 1), new Find("blood_clotting", 4, 1), new Find("syringe", 6, 1),
            new Find("naloxone_vial", 3, 1), new Find("opium_vial", 2, 1), new Find("morphine_vial", 2, 1), new Find("ceftriaxone", 2, 1),
            new Find("antiserum", 2, 1), new Find("makeshift_lrd", 2, 1), new Find("bone_welding", 1, 1), new Find("thermometer", 4, 1),
            new Find("simple_ear_protection", 2, 1), new Find("small_medibag", 1, 1), new Find("auto_pump", 1, 1));

    public CrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRACKS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACKS);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || player.isCreative()) return;
        ItemStack tool = player.getMainHandItem();
        if (!tool.canPerformAction(ToolActions.AXE_DIG)) {
            thud(server, pos, player, "axe");
            return;
        }
        if (!isCritical(player)) {
            thud(server, pos, player, "critical");
            return;
        }
        tool.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        int cracks = state.getValue(CRACKS);
        server.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.2);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.1);
        server.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.6F, 0.75F + cracks * 0.1F);
        if (cracks < 3) {
            server.setBlock(pos, state.setValue(CRACKS, cracks + 1), 3);
        } else {
            server.destroyBlock(pos, false, player);
            server.playSound(null, pos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.7F, 0.9F);
            spill(server, pos);
        }
    }

    private static void thud(ServerLevel level, BlockPos pos, Player player, String hint) {
        level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 0.6F);
        player.displayClientMessage(Component.translatable("message.deeperslate.crate." + hint), true);
    }

    /** The same rules as for hitting a creature. */
    private static boolean isCritical(Player player) {
        return player.fallDistance > 0 && !player.onGround() && !player.onClimbable() && !player.isInWater() && !player.isPassenger()
                && !player.hasEffect(MobEffects.BLINDNESS) && player.getAttackStrengthScale(0.5F) > 0.84F;
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        super.onBlockExploded(state, level, pos, explosion);
        if (level instanceof ServerLevel server) spill(server, pos);
    }

    private static void spill(ServerLevel level, BlockPos pos) {
        for (ItemStack stack : supplies(level.random)) popResource(level, pos, stack);
    }

    /** One to three different things. */
    public static List<ItemStack> supplies(RandomSource random) {
        List<Find> left = new ArrayList<>();
        for (Find find : SUPPLIES) if (ForgeRegistries.ITEMS.containsKey(new ResourceLocation(PAIN, find.item))) left.add(find);
        List<ItemStack> found = new ArrayList<>();
        int amount = 1 + random.nextInt(3);
        // Without Prototype: Pain there is only an ordinary miner's kit.
        if (left.isEmpty()) {
            Item[] plain = {Items.TORCH, Items.BREAD, Items.IRON_INGOT, Items.STRING, Items.LEATHER};
            for (int i = 0; i < amount; i++) found.add(new ItemStack(plain[random.nextInt(plain.length)], 1 + random.nextInt(3)));
            return found;
        }
        for (int i = 0; i < amount && !left.isEmpty(); i++) {
            int pick = random.nextInt(left.stream().mapToInt(Find::weight).sum());
            for (Find find : left) {
                pick -= find.weight;
                if (pick >= 0) continue;
                ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(PAIN, find.item)), 1 + random.nextInt(find.most));
                fill(stack);
                found.add(stack);
                left.remove(find);
                break;
            }
        }
        return found;
    }

    /** Vials and kits keep their contents in the stack, and Prototype: Pain has a method that fills new ones. */
    private static void fill(ItemStack stack) {
        // Bottles and dressings call it differently, and so do versions of the mod.
        for (String name : new String[] {"setupDefault", "setupDefaults"}) {
            try {
                stack.getItem().getClass().getMethod(name, ItemStack.class).invoke(stack.getItem(), stack);
                break;
            } catch (ReflectiveOperationException e) {
                // Nothing to fill, or the other name.
            }
        }
        stack.setCount(Math.min(stack.getCount(), stack.getMaxStackSize()));
    }
}
