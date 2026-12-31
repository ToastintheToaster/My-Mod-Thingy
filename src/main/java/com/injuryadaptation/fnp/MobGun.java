package com.injuryadaptation.fnp;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Single-shot guns that mobs can carry. Reload is in ticks, 20 to a second. */
public record MobGun(String item, Ammo ammo, int reload, int weight, boolean pillagerOnly, int shots, int pause) {
    /** The first five turn up on their own. The rest only come from spawn eggs or commands. */
    public static final List<MobGun> ALL = List.of(
            new MobGun("flinter", Ammo.COPPER, 80, 4, false),
            new MobGun("pistol", Ammo.COPPER, 80, 3, false),
            new MobGun("arquebus", Ammo.CAST_IRON, 110, 3, false),
            new MobGun("musket", Ammo.CAST_IRON, 100, 2, false),
            new MobGun("blunderbuss", Ammo.CAST_IRON_BUCKSHOT, 110, 2, true),
            egg("bayonet_musket", "cast_iron_round_shot", 100, 1, 0),
            egg("rifle", "steel_roundshot", 110, 1, 0),
            egg("trapdoor_rifle", "rifle_round", 55, 1, 0),
            egg("bolt_action_rifle", "rifle_round", 80, 5, 28),
            egg("bayonet_bolt_action_rifle", "rifle_round", 80, 5, 28),
            egg("closed_bolt_mag_rifle", "rifle_round", 90, 10, 9),
            egg("gas_operated_assault_rifle", "rifle_round", 90, 12, 5),
            egg("antimaterielrifle", "heavy_steel_roundshot", 120, 3, 45),
            egg("big_game", "heavy_cast_iron_roundshot", 120, 1, 0),
            egg("machine_gun", "rifle_round", 140, 24, 4),
            egg("open_bolt_smg", "pistol_round", 80, 16, 4),
            egg("single_action_revolver", "pistol_round", 100, 6, 14),
            egg("blowback_handgun", "pistol_round", 70, 8, 9),
            egg("handgun_pistol", "pistol_round", 70, 8, 9),
            egg("broomhandlepistol", "pistol_round", 80, 10, 9),
            egg("volleygun", "copper_volleyshot", 120, 1, 0),
            egg("bruttbuss", "steel_buckshot", 120, 1, 0),
            egg("donderbuss", "steel_buckshot", 120, 1, 0),
            egg("flinterbus", "cast_iron_buckshot", 90, 1, 0),
            egg("shotgun", "shotgun_shell", 100, 6, 22),
            egg("gas_operated_shotgun", "shotgun_shell", 100, 6, 12),
            egg("break_action_coachgun", "shotgun_shell", 70, 2, 12),
            egg("hand_gonne", "cast_iron_bomb", 130, 1, 0),
            egg("log_cannon", "cast_iron_bomb", 160, 1, 0),
            egg("greek_fire", "greek_fire_charge", 120, 1, 0));

    private MobGun(String item, Ammo ammo, int reload, int weight, boolean pillagerOnly) {
        this(item, ammo, reload, weight, pillagerOnly, 1, 0);
    }

    private static MobGun egg(String item, String ammo, int reload, int shots, int pause) {
        return new MobGun(item, Ammo.ALL.stream().filter(a -> a.item().equals(ammo)).findFirst().orElseThrow(), reload, 0, true, shots, pause);
    }

    /** Other versions of Flint'N'Powder name some bullets differently; plain copper ones have always been there. */
    public Ammo loaded() {
        return ammo.available() ? ammo : Ammo.COPPER;
    }

    public boolean isUsable() {
        return Ammo.item(item) != null && loaded().available();
    }

    @Nullable
    public static MobGun of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !id.getNamespace().equals(Ammo.MOD_ID)) return null;
        for (MobGun gun : ALL) {
            if (gun.item.equals(id.getPath())) return gun;
        }
        return null;
    }
}
