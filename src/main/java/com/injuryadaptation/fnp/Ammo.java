package com.injuryadaptation.fnp;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Flint'N'Powder bullets: the projectile each one becomes and its listed damage. Everything is
 * looked up by name, so nothing here needs that mod to be installed.
 */
public record Ammo(String item, String projectile, int pellets, float damage, float spread, String sound) {
    public static final String MOD_ID = "flintnpowder";
    private static final float SPEED = 5.0F;

    public static final Ammo COPPER = new Ammo("copper_roundshot_item", "copper_roundshot", 1, 15, 1, "pistol");
    public static final Ammo CAST_IRON = new Ammo("cast_iron_round_shot", "musket_bullet", 1, 18, 1, "musketfire");
    public static final Ammo CAST_IRON_BUCKSHOT = new Ammo("cast_iron_buckshot", "musket_bullet", 6, 6, 6, "blunderbuss");

    public static final List<Ammo> ALL = List.of(COPPER, CAST_IRON, CAST_IRON_BUCKSHOT,
            new Ammo("steel_roundshot", "steel_round_shot_proj", 1, 21, 1, "musketfire"),
            new Ammo("golden_roundshot", "golden_roundshot_proj", 1, 24, 1, "rifle"),
            new Ammo("heavy_cast_iron_roundshot", "heavy_cast_iron_roundshot_proj", 1, 24, 1, "biggameshot"),
            new Ammo("heavy_steel_roundshot", "heavy_steel_roundshot_proj", 1, 30, 1, "biggameshot"),
            new Ammo("cast_iron_bomb", "cast_iron_bomb_proj", 1, 6, 1, "handgonne"),
            new Ammo("steel_buckshot", "steel_round_shot_proj", 6, 7, 6, "blunderbuss"),
            new Ammo("flaming_buckshot", "greek_fire_proj", 6, 3, 6, "blunderbuss"),
            new Ammo("greek_fire_buckshot", "greek_fire_proj", 8, 3, 8, "handgonne"),
            new Ammo("greek_fire_charge", "greek_fire_proj", 10, 2, 4, "handgonne"),
            new Ammo("copper_volleyshot", "copper_roundshot", 4, 8, 4, "pistol"),
            new Ammo("pistol_round", "copper_roundshot", 1, 12, 1, "pistol"),
            new Ammo("rifle_round", "copper_roundshot", 1, 21, 0.5F, "rifle"),
            new Ammo("shotgun_shell", "copper_roundshot", 6, 9, 6, "biggameshot"));

    /** Null when Flint'N'Powder isn't installed or doesn't have it. */
    @Nullable
    public static Item item(String name) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(MOD_ID, name));
        return item == Items.AIR ? null : item;
    }

    /** False on Flint'N'Powder versions that don't have this bullet or its projectile. */
    public boolean available() {
        return item(item) != null && ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation(MOD_ID, projectile));
    }

    public static void play(ServerLevel level, Vec3 pos, String name, SoundSource source, float volume) {
        SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(MOD_ID, name));
        if (sound != null) level.playSound(null, pos.x, pos.y, pos.z, sound, source, volume, 1.0F);
    }

    /** Launches the bullet's projectiles. Returns false if they don't exist. */
    public boolean fire(ServerLevel level, Vec3 from, Vec3 direction, @Nullable LivingEntity shooter, float damageScale,
            float extraSpread) {
        ResourceLocation id = new ResourceLocation(MOD_ID, projectile);
        if (!available()) return false;
        for (int i = 0; i < pellets; i++) {
            Entity entity = ForgeRegistries.ENTITY_TYPES.getValue(id).create(level);
            if (!(entity instanceof AbstractArrow bullet)) return false;
            bullet.setPos(from);
            bullet.setOwner(shooter);
            bullet.pickup = AbstractArrow.Pickup.DISALLOWED;
            bullet.setSilent(true);
            // Arrows deal their base damage times their speed.
            bullet.setBaseDamage(damage * damageScale / SPEED);
            bullet.shoot(direction.x, direction.y, direction.z, SPEED, spread + extraSpread);
            level.addFreshEntity(bullet);
        }
        play(level, from, sound, shooter == null ? SoundSource.BLOCKS : shooter.getSoundSource(), 2.0F);
        Vec3 muzzle = from.add(direction.normalize().scale(0.6));
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.1, 0.1, 0.1, 0.02);
        return true;
    }

    public boolean fire(ServerLevel level, Vec3 from, Direction direction) {
        return fire(level, from, Vec3.atLowerCornerOf(direction.getNormal()), null, 1.0F, 0.0F);
    }
}
