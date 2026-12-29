package com.injuryadaptation.client;

import com.injuryadaptation.InjuryAdaptation;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.fnp.Ammo;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Flint'N'Powder raises a player's gun only when it is loaded and only in the right hand. This
 * holds any of its guns up, in whichever hand is working.
 */
@Mod.EventBusSubscriber(modid = InjuryAdaptation.MOD_ID, value = Dist.CLIENT)
public final class GunPoses {
    private static final Set<String> GUNS = Set.of("arquebus", "bayonet_bolt_action_rifle", "bayonet_musket", "big_game",
            "blowback_handgun", "blunderbuss", "bolt_action_rifle", "break_action_coachgun", "bruttbuss",
            "closed_bolt_mag_rifle", "flinter", "flinterbus", "gas_operated_shotgun", "hand_gonne", "greek_fire",
            "log_cannon", "musket", "open_bolt_smg", "pistol", "rifle", "shotgun", "single_action_revolver",
            "trapdoor_rifle", "volleygun");
    private static final ResourceLocation RELOADING = new ResourceLocation(Ammo.MOD_ID, "reloading_animation_render");

    // Last, so Flint'N'Powder has already set its own pose.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!isGun(player.getMainHandItem()) || player.isSleeping() || player.isVisuallySwimming()
                || PainBridge.isUnconscious(player)) {
            return;
        }
        PlayerModel<?> model = event.getRenderer().getModel();
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        HumanoidModel.ArmPose current = right ? model.rightArmPose : model.leftArmPose;
        HumanoidModel.ArmPose pose = current == HumanoidModel.ArmPose.CROSSBOW_CHARGE || isReloading(player)
                ? HumanoidModel.ArmPose.CROSSBOW_CHARGE : HumanoidModel.ArmPose.BOW_AND_ARROW;
        if (right) model.rightArmPose = pose;
        else model.leftArmPose = pose;
    }

    private static boolean isGun(ItemStack stack) {
        ResourceLocation id = stack.isEmpty() ? null : ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && id.getNamespace().equals(Ammo.MOD_ID) && GUNS.contains(id.getPath());
    }

    private static boolean isReloading(Player player) {
        MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(RELOADING);
        return effect != null && player.hasEffect(effect);
    }

    private GunPoses() {}
}
