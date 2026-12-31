package com.injuryadaptation.fnp;

import com.injuryadaptation.Config;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Aim, fire once, then reload in three visible steps: powder, bullet, ramrod. What the mob is
 * loading sits in its offhand, which is also how clients know to show the reloading pose.
 */
public class GunGoal extends Goal {
    /** Ticks left until loaded. Saved with the mob, so it can't skip a reload. */
    private static final String RELOAD_TAG = "InjuryAdaptationReload";
    private static final double RANGE = 18.0;
    private static final double TOO_CLOSE = 7.0;
    private static final int AIM_TICKS = 25;
    private static final int STEPS = 3;

    private final PathfinderMob mob;
    private int aim;
    private int step = -1;
    private int fired;

    public GunGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    private MobGun gun() {
        return MobGun.of(mob.getMainHandItem());
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && gun() != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mob.setAggressive(true);
        aim = AIM_TICKS;
        step = -1;
    }

    @Override
    public void stop() {
        mob.setAggressive(false);
        mob.getNavigation().stop();
        if (step >= 0) hold(ItemStack.EMPTY);
        step = -1;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        MobGun gun = gun();
        if (target == null || gun == null || !(mob.level() instanceof ServerLevel level)) return;
        double distance = mob.distanceTo(target);
        boolean visible = mob.getSensing().hasLineOfSight(target);
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);

        int reload = mob.getPersistentData().getInt(RELOAD_TAG);
        if (reload > 0) {
            if (distance < TOO_CLOSE && mob.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 10, 5, target.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.0);
            }
            reload(level, gun, reload - 1);
            return;
        }

        if (distance <= RANGE && visible) {
            mob.getNavigation().stop();
            if (--aim <= 0) shoot(level, gun, target);
        } else {
            aim = Math.max(aim, AIM_TICKS / 2);
            mob.getNavigation().moveTo(target, 1.0);
        }
    }

    private void reload(ServerLevel level, MobGun gun, int left) {
        mob.getPersistentData().putInt(RELOAD_TAG, left);
        if (left <= 0) {
            hold(ItemStack.EMPTY);
            step = -1;
            aim = AIM_TICKS;
            Ammo.play(level, mob.position(), "flintprime", mob.getSoundSource(), 1.0F);
            return;
        }
        int current = Math.min(STEPS - 1, (gun.reload() - left) * STEPS / gun.reload());
        if (current == step) return;
        step = current;
        String name = current == 1 ? gun.loaded().item() : "ramrod";
        Item item = current == 0 ? Items.GUNPOWDER : Ammo.item(name);
        hold(item == null ? ItemStack.EMPTY : new ItemStack(item));
        if (current == 2) Ammo.play(level, mob.position(), "ramrod", mob.getSoundSource(), 1.0F);
    }

    private void shoot(ServerLevel level, MobGun gun, LivingEntity target) {
        Vec3 from = new Vec3(mob.getX(), mob.getEyeY() - 0.1, mob.getZ());
        Vec3 direction = target.getBoundingBox().getCenter().subtract(from);
        float unsteady = 9.0F - level.getDifficulty().getId() * 2.0F;
        gun.loaded().fire(level, from, direction, mob, Config.MOB_GUN_DAMAGE.get().floatValue(), unsteady);
        if (++fired < gun.shots()) {
            aim = gun.pause();
            return;
        }
        fired = 0;
        mob.getPersistentData().putInt(RELOAD_TAG, gun.reload());
    }

    private void hold(ItemStack stack) {
        mob.setItemSlot(EquipmentSlot.OFFHAND, stack);
        // These are props, not loot.
        mob.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
    }
}
