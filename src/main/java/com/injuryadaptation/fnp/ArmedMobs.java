package com.injuryadaptation.fnp;

import com.injuryadaptation.Config;
import com.injuryadaptation.InjuryAdaptation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Gives some skeletons, strays and pillagers Flint'N'Powder guns, and teaches them to use them. */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID)
public final class ArmedMobs {
    /** Marks mobs that already had their one chance at a gun. */
    private static final String ROLLED_TAG = "InjuryAdaptationGunRolled";

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !ModList.get().isLoaded(Ammo.MOD_ID)
                || !(event.getEntity() instanceof PathfinderMob mob)) {
            return;
        }
        boolean pillager = mob.getType() == EntityType.PILLAGER;
        if (!pillager && mob.getType() != EntityType.SKELETON && mob.getType() != EntityType.STRAY) return;

        if (!mob.getPersistentData().getBoolean(ROLLED_TAG)) {
            mob.getPersistentData().putBoolean(ROLLED_TAG, true);
            double chance = (pillager ? Config.PILLAGER_GUN_CHANCE : Config.SKELETON_GUN_CHANCE).get();
            Item usual = pillager ? Items.CROSSBOW : Items.BOW;
            if (mob.getMainHandItem().is(usual) && !mob.hasCustomName() && mob.getRandom().nextDouble() < chance) {
                arm(mob, pillager);
            }
        }
        // Does nothing unless the mob holds a gun, however it got it. Runs before bow and melee goals.
        mob.goalSelector.addGoal(3, new GunGoal(mob));
    }

    /** This mob's weapon has been decided. */
    static void markRolled(PathfinderMob mob) {
        mob.getPersistentData().putBoolean(ROLLED_TAG, true);
    }

    private static void arm(PathfinderMob mob, boolean pillager) {
        RandomSource random = mob.getRandom();
        int total = 0;
        for (MobGun gun : MobGun.ALL) {
            if (pillager || !gun.pillagerOnly()) total += gun.weight();
        }
        int pick = random.nextInt(total);
        for (MobGun gun : MobGun.ALL) {
            if (!pillager && gun.pillagerOnly()) continue;
            pick -= gun.weight();
            if (pick < 0) {
                Item item = Ammo.item(gun.item());
                if (item != null && gun.ammo().available()) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
                return;
            }
        }
    }

    private ArmedMobs() {}
}
