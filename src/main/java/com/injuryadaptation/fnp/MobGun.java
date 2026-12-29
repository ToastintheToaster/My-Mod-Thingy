package com.injuryadaptation.fnp;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Single-shot guns that mobs can carry. Reload is in ticks, 20 to a second. */
public record MobGun(String item, Ammo ammo, int reload, int weight, boolean pillagerOnly) {
    public static final List<MobGun> ALL = List.of(
            new MobGun("flinter", Ammo.COPPER, 80, 4, false),
            new MobGun("pistol", Ammo.COPPER, 80, 3, false),
            new MobGun("arquebus", Ammo.CAST_IRON, 110, 3, false),
            new MobGun("musket", Ammo.CAST_IRON, 100, 2, false),
            new MobGun("blunderbuss", Ammo.CAST_IRON_BUCKSHOT, 110, 2, true));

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
