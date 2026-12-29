package com.injuryadaptation.fnp;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

/** Dispensers fire Flint'N'Powder bullets, using one gunpowder from the same dispenser per shot. */
public final class AmmoDispensing {
    private static final Map<Item, Ammo> BULLETS = new HashMap<>();

    public static void register() {
        for (Ammo ammo : Ammo.ALL) {
            if (!ammo.available()) continue;
            Item item = Ammo.item(ammo.item());
            BULLETS.put(item, ammo);
            DispenserBlock.registerBehavior(item, new BulletBehavior(ammo));
        }
        if (!BULLETS.isEmpty()) DispenserBlock.registerBehavior(Items.GUNPOWDER, new GunpowderBehavior());
    }

    private static boolean fire(BlockSource source, Ammo ammo) {
        var position = DispenserBlock.getDispensePosition(source);
        return ammo.fire(source.getLevel(), new Vec3(position.x(), position.y(), position.z()),
                source.getBlockState().getValue(DispenserBlock.FACING));
    }

    /** Without gunpowder the dispenser just clicks and keeps the bullet. */
    private static class BulletBehavior extends OptionalDispenseItemBehavior {
        private final Ammo ammo;

        BulletBehavior(Ammo ammo) {
            this.ammo = ammo;
        }

        @Override
        protected ItemStack execute(BlockSource source, ItemStack stack) {
            Container dispenser = source.getEntity();
            setSuccess(false);
            for (int i = 0; i < dispenser.getContainerSize(); i++) {
                ItemStack other = dispenser.getItem(i);
                if (other.is(Items.GUNPOWDER)) {
                    if (fire(source, ammo)) {
                        setSuccess(true);
                        other.shrink(1);
                        stack.shrink(1);
                        dispenser.setChanged();
                    }
                    break;
                }
            }
            return stack;
        }
    }

    /** Dispensers pick a random slot; when they pick the gunpowder, use it on a bullet instead of throwing it out. */
    private static class GunpowderBehavior implements DispenseItemBehavior {
        private final DispenseItemBehavior normal = new DefaultDispenseItemBehavior();

        @Override
        public ItemStack dispense(BlockSource source, ItemStack gunpowder) {
            Container dispenser = source.getEntity();
            for (int i = 0; i < dispenser.getContainerSize(); i++) {
                ItemStack other = dispenser.getItem(i);
                Ammo ammo = other.isEmpty() ? null : BULLETS.get(other.getItem());
                if (ammo != null && fire(source, ammo)) {
                    other.shrink(1);
                    gunpowder.shrink(1);
                    dispenser.setChanged();
                    source.getLevel().levelEvent(1000, source.getPos(), 0);
                    return gunpowder;
                }
            }
            return normal.dispense(source, gunpowder);
        }
    }

    private AmmoDispensing() {}
}
