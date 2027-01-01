package com.injuryadaptation.zombie;

import com.injuryadaptation.Config;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

/** Two or more zombies break any door that opens by hand, and one alone is enough for glass with someone behind it. Runs beside walking and attacking. */
public class BreakInGoal extends Goal {
    private static final int DOOR = 300;
    private static final int GLASS = 45;
    private static final int PANE = 22;
    private static final int FORGOTTEN = 40;

    /** What several of them are working on together. */
    private static final class Damage {
        final Map<Integer, Long> hands = new HashMap<>();
        float done;
        long last;
        int stage = -1;
    }

    private static final Map<Level, Map<BlockPos, Damage>> WORK = new WeakHashMap<>();

    private final Zombie zombie;
    @Nullable private BlockPos at;
    private int looked;

    public BreakInGoal(Zombie zombie) {
        this.zombie = zombie;
        setFlags(EnumSet.noneOf(Flag.class));
    }

    /** See-through, and thin enough to break. */
    public static boolean isGlass(BlockState state) {
        return (state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES)) && !state.is(Tags.Blocks.GLASS_TINTED);
    }

    /** Whether nothing but glass is in the way. */
    public static boolean seesThroughGlass(LivingEntity from, Entity to) {
        Vec3 start = from.getEyePosition();
        Vec3 end = to.getEyePosition();
        Vec3 way = end.subtract(start);
        if (way.lengthSqr() > 48 * 48) return false;
        Vec3 step = way.normalize().scale(0.25);
        Vec3 now = start;
        for (int i = 0; i < 24; i++) {
            BlockHitResult hit = from.level().clip(new ClipContext(now, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, from));
            if (hit.getType() == HitResult.Type.MISS) return true;
            if (!isGlass(from.level().getBlockState(hit.getBlockPos()))) return false;
            now = hit.getLocation().add(step);
            if (now.distanceToSqr(start) >= way.lengthSqr()) return true;
        }
        return false;
    }

    @Override
    public boolean canUse() {
        if (!Config.ZOMBIES_BREAK_IN.get() || zombie.getTarget() == null || !zombie.isAlive()) {
            openDoors(false);
            return false;
        }
        if (++looked % 10 == 0) {
            // Alone it looks for another way in; with others around, straight at the door.
            openDoors(zombie.level().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(7, 3, 7), other -> other != zombie && other.getTarget() != null).size() > 0);
        }
        at = find();
        return at != null && ForgeEventFactory.getMobGriefingEvent(zombie.level(), zombie);
    }

    private void openDoors(boolean open) {
        if (zombie.getNavigation() instanceof GroundPathNavigation ground) ground.setCanOpenDoors(open);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Nullable
    private BlockPos find() {
        LivingEntity target = zombie.getTarget();
        if (target == null) return null;
        Level level = zombie.level();
        Vec3 way = target.position().subtract(zombie.position()).multiply(1, 0, 1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(zombie.getX() - 0.9, zombie.getY(), zombie.getZ() - 0.9),
                BlockPos.containing(zombie.getX() + 0.9, zombie.getY() + 1, zombie.getZ() + 0.9))) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock) || !DoorBlock.isWoodenDoor(state) || state.getValue(DoorBlock.OPEN)) continue;
            Vec3 there = Vec3.atBottomCenterOf(pos).subtract(zombie.position()).multiply(1, 0, 1);
            // The door has to be on the way to them, not just next to it.
            if (way.lengthSqr() < 0.3 || there.normalize().dot(way.normalize()) < 0.1 || way.lengthSqr() < there.lengthSqr()) continue;
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.immutable();
        }
        // With a sill in front, the pane above the head has to go too before anything fits through.
        Vec3 front = zombie.position().add(way.normalize().scale(0.8));
        boolean sill = !level.getBlockState(BlockPos.containing(front.x, zombie.getY() + 0.1, front.z)).getCollisionShape(level, BlockPos.containing(front.x, zombie.getY() + 0.1, front.z)).isEmpty();
        for (double height : sill ? new double[] {zombie.getEyeHeight(), 1.4, 2.4} : new double[] {zombie.getEyeHeight(), 0.4}) {
            Vec3 from = zombie.position().add(0, height, 0);
            Vec3 to = new Vec3(target.getX(), height > 2 ? from.y : target.getY() + Math.min(height, target.getBbHeight() * 0.9), target.getZ()).subtract(from);
            BlockHitResult hit = level.clip(new ClipContext(from, from.add(to.normalize().scale(Math.min(1.7, to.length()))),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, zombie));
            if (hit.getType() == HitResult.Type.BLOCK && isGlass(level.getBlockState(hit.getBlockPos()))) return hit.getBlockPos().immutable();
        }
        return null;
    }

    @Override
    public void tick() {
        Level level = zombie.level();
        if (at == null) return;
        long time = level.getGameTime();
        Map<BlockPos, Damage> all = WORK.computeIfAbsent(level, any -> new HashMap<>());
        all.entrySet().removeIf(old -> {
            if (time - old.getValue().last <= FORGOTTEN) return false;
            show(level, old.getKey(), -1);
            return true;
        });
        Damage damage = all.computeIfAbsent(at, any -> new Damage());
        damage.last = time;
        damage.hands.put(zombie.getId(), time);
        damage.hands.values().removeIf(last -> time - last > 15);
        BlockState state = level.getBlockState(at);
        boolean door = state.getBlock() instanceof DoorBlock;
        if (door && damage.hands.size() < 2) return;
        int needed = door ? DOOR : state.is(Tags.Blocks.GLASS_PANES) ? PANE : GLASS;
        damage.done += 1;
        if (zombie.getRandom().nextInt(16) == 0) {
            zombie.swing(InteractionHand.MAIN_HAND);
            SoundEvent sound = door ? SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR : SoundEvents.GLASS_HIT;
            level.playSound(null, at, sound, zombie.getSoundSource(), door ? 0.8F : 1.2F, 0.8F + zombie.getRandom().nextFloat() * 0.2F);
        }
        int stage = Math.min(9, (int) (damage.done * 10 / needed));
        if (stage != damage.stage) {
            damage.stage = stage;
            show(level, at, stage);
        }
        if (damage.done < needed) return;
        Set<BlockPos> gone = new HashSet<>();
        gone.add(at);
        show(level, at, -1);
        all.keySet().removeAll(gone);
        if (door) level.playSound(null, at, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, zombie.getSoundSource(), 1, 1);
        level.destroyBlock(at, false, zombie);
        at = null;
    }

    /** Seen through a window without a way around: walks up to the window instead of along the wall. */
    public static class ToWindow extends Goal {
        private final Zombie zombie;
        @Nullable private Vec3 before;
        @Nullable private Vec3 known;
        private int until;
        private int again;
        private int left;

        public ToWindow(Zombie zombie) {
            this.zombie = zombie;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (--again > 0) return false;
            again = 2;
            LivingEntity target = zombie.getTarget();
            if (target == null || !Config.ZOMBIES_BREAK_IN.get() || !zombie.onGround() || !ForgeEventFactory.getMobGriefingEvent(zombie.level(), zombie)) return false;
            before = window(target);
            if (before != null) {
                known = before;
                until = zombie.tickCount + 300;
            } else if (known != null && zombie.tickCount < until && zombie.distanceToSqr(known) < 400) {
                // Out of sight behind the wall: back to where they were last seen.
                before = known;
            }
            if (before == null) return false;
            again = 15;
            var around = zombie.getNavigation().createPath(target, 0);
            return around == null || !around.canReach();
        }

        /** In front of the first glass between the two, null if there is none or something else is in the way. */
        @Nullable
        private Vec3 window(LivingEntity target) {
            Vec3 eyes = zombie.getEyePosition();
            BlockHitResult hit = zombie.level().clip(new ClipContext(eyes, target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, zombie));
            if (hit.getType() != HitResult.Type.BLOCK || !isGlass(zombie.level().getBlockState(hit.getBlockPos())) || !seesThroughGlass(zombie, target)) return null;
            Vec3 back = eyes.subtract(hit.getLocation()).multiply(1, 0, 1);
            if (back.lengthSqr() < 1.0E-4) return null;
            Vec3 spot = hit.getLocation().add(back.normalize().scale(0.6));
            return new Vec3(spot.x, zombie.getY(), spot.z);
        }

        @Override
        public void start() {
            left = 200;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = zombie.getTarget();
            if (--left <= 0 || target == null || before == null) return false;
            if (left % 10 != 0) return true;
            // One pane gone is not a way in yet: stays until it can walk through or reach them.
            if (zombie.distanceToSqr(target) < 4) return false;
            var around = zombie.getNavigation().createPath(target, 0);
            return around == null || !around.canReach();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = zombie.getTarget();
            if (before == null || target == null) return;
            zombie.getLookControl().setLookAt(target, 30, 30);
            // The last bit straight on: paths end in the middle of a block.
            if (zombie.position().subtract(before).horizontalDistanceSqr() < 5) zombie.getMoveControl().setWantedPosition(before.x, zombie.getY(), before.z, 1);
            else if (left % 10 == 9) zombie.getNavigation().moveTo(before.x, before.y, before.z, 1);
        }

        @Override
        public void stop() {
            zombie.getNavigation().stop();
            before = null;
        }
    }

    private static void show(Level level, BlockPos pos, int stage) {
        level.destroyBlockProgress(0x40000000 | pos.hashCode() & 0xFFFFFF, pos, stage);
    }
}
