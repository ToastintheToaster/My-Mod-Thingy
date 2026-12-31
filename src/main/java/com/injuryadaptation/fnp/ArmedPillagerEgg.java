package com.injuryadaptation.fnp;

import com.injuryadaptation.Registry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** Spawns a pillager with one particular Flint'N'Powder gun. */
public class ArmedPillagerEgg extends Item {
    private static final String GUN = "Gun";
    private static final int CLOTHES = 0x4D4F57;
    private static final int[] SPOTS = {0xB87333, 0x8E949E, 0xC9A34A, 0x6F8F5A, 0xA6533F, 0x5C7FA3};

    public ArmedPillagerEgg(Properties properties) {
        super(properties);
    }

    public static ItemStack with(MobGun gun) {
        ItemStack stack = new ItemStack(Registry.ARMED_PILLAGER_EGG.get());
        stack.getOrCreateTag().putString(GUN, gun.item());
        return stack;
    }

    /** One for every gun that the installed version of Flint'N'Powder has. */
    public static List<ItemStack> all() {
        return MobGun.ALL.stream().filter(MobGun::isUsable).map(ArmedPillagerEgg::with).toList();
    }

    private static String gun(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getString(GUN) : "";
    }

    public static int color(ItemStack stack, int layer) {
        return layer == 0 ? CLOTHES : SPOTS[Math.floorMod(gun(stack).hashCode(), SPOTS.length)];
    }

    @Override
    public Component getName(ItemStack stack) {
        Item gun = gun(stack).isEmpty() ? null : Ammo.item(gun(stack));
        return gun == null ? super.getName(stack) : Component.translatable("item.injury_adaptation.armed_pillager_spawn_egg.with", gun.getDescription());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack stack = context.getItemInHand();
        Item gun = gun(stack).isEmpty() ? null : Ammo.item(gun(stack));
        if (gun == null) return InteractionResult.FAIL;
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.getCollisionShape(level, pos).isEmpty()) pos = pos.relative(context.getClickedFace());
        spawn(level, pos, new ItemStack(gun), context.getClickedFace() == Direction.UP);
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    public static Pillager spawn(ServerLevel level, BlockPos pos, ItemStack gun, boolean onTop) {
        // Everything has to be settled before the pillager joins the world, where it could be given another weapon.
        Pillager pillager = EntityType.PILLAGER.create(level, null, null, pos, MobSpawnType.SPAWN_EGG, onTop, false);
        if (pillager == null) return null;
        ArmedMobs.markRolled(pillager);
        pillager.setItemSlot(EquipmentSlot.MAINHAND, gun);
        level.addFreshEntityWithPassengers(pillager);
        pillager.playAmbientSound();
        return pillager;
    }
}
