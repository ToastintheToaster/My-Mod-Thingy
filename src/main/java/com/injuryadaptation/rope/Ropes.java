package com.injuryadaptation.rope;

import com.injuryadaptation.Network;
import com.injuryadaptation.PainBridge;
import com.injuryadaptation.Registry;
import com.injuryadaptation.compat.Ragdolls;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** All hanging ropes, where they can go, and who is holding on to one. */
public final class Ropes {
    private static final float MOST = 64;
    private static final float SHORTEST = 1.5F;
    private static final double REACH = 5;
    /** How far the hook sits from the wall, so the rope hangs free. */
    private static final double GAP = 0.13;

    /** Ropes are longer than the game looks around an entity for, so they are listed here. */
    private static final Map<Level, Set<RopeEntity>> ALL = new WeakHashMap<>();
    private static final Map<Player, RopeEntity> HELD = new WeakHashMap<>();

    private Ropes() {}

    static synchronized void add(RopeEntity rope) {
        ALL.computeIfAbsent(rope.level(), l -> ConcurrentHashMap.newKeySet()).add(rope);
    }

    static synchronized void remove(RopeEntity rope) {
        Set<RopeEntity> ropes = ALL.get(rope.level());
        if (ropes != null) ropes.remove(rope);
    }

    public static synchronized Collection<RopeEntity> in(Level level) {
        return ALL.getOrDefault(level, Set.of());
    }

    /** Free length below a point, up to a limit. */
    private static float room(Level level, Vec3 from, float most) {
        float down = 0.25F;
        while (down < most && from.y - down > level.getMinBuildHeight() && !RopeBody.isSolid(level, from.add(0, -down, 0))) down += 0.25F;
        return Math.min(most, down);
    }

    static float roomToExtend(RopeEntity rope) {
        float most = Math.min(RopeItem.LONGEST, MOST - rope.length());
        return most <= 0 ? 0 : room(rope.level(), rope.position().add(0, -rope.length() + 0.3, 0), most + 0.3F) - 0.3F;
    }

    private static boolean hang(Level level, BlockPos block, Vec3 at) {
        float length = room(level, at, RopeItem.LONGEST);
        if (length < SHORTEST) return false;
        RopeEntity rope = new RopeEntity(Registry.HANGING_ROPE.get(), level);
        rope.setPos(at);
        rope.hang(block, length);
        level.addFreshEntity(rope);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 1.2F);
        return true;
    }

    private static boolean isOpen(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Hooks a thrown rope to what it hit. On top of a block it slides to the edge the thrower stands by. */
    static boolean hook(Level level, BlockHitResult hit, Vec3 from) {
        BlockPos block = hit.getBlockPos();
        if (isOpen(level, block)) return false;
        Direction face = hit.getDirection();
        if (face == Direction.DOWN) return hang(level, block, hit.getLocation().add(0, -0.05, 0));
        if (face != Direction.UP) return hang(level, block, hit.getLocation().add(Vec3.atLowerCornerOf(face.getNormal()).scale(GAP)));
        Vec3 back = from.subtract(hit.getLocation());
        Direction way = Direction.getNearest(back.x, 0, back.z);
        for (int i = 0; i < 3; i++) {
            BlockPos beside = block.relative(way);
            if (isOpen(level, beside)) return isOpen(level, beside.below()) && hang(level, block, edge(block, way));
            if (!isOpen(level, beside.above())) return false;
            block = beside;
        }
        return false;
    }

    private static Vec3 edge(BlockPos block, Direction way) {
        return Vec3.atCenterOf(block).add(way.getStepX() * (0.5 + GAP), 0.46, way.getStepZ() * (0.5 + GAP));
    }

    /** Lets a rope down over the edge in front of the player. */
    static boolean letDown(Player player) {
        Level level = player.level();
        BlockPos block = player.getOnPos();
        Direction way = player.getDirection();
        if (isOpen(level, block)) {
            // Sneaking over the edge: the block that holds the player is behind.
            block = block.relative(way.getOpposite());
            if (isOpen(level, block)) return false;
        }
        for (int i = 0; i < 2; i++) {
            BlockPos beside = block.relative(way);
            if (isOpen(level, beside)) return isOpen(level, beside.below()) && hang(level, block, edge(block, way));
            block = beside;
        }
        return false;
    }

    /** The rope a player looks at, or is climbing. The server only knows roughly how it swings. */
    @Nullable
    public static RopeEntity aimedAt(Player player) {
        RopeEntity held = HELD.get(player);
        if (held != null && held.isAlive()) return held;
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        RopeEntity best = null;
        double nearest = REACH;
        for (RopeEntity rope : in(player.level())) {
            for (float down = 0.2F; down <= rope.length(); down += 0.4F) {
                Vec3 to = rope.position().add(0, -down, 0).subtract(eyes);
                double far = to.dot(look);
                if (far <= 0 || far >= nearest) continue;
                if (to.subtract(look.scale(far)).length() < 0.35 + down * 0.03) {
                    nearest = far;
                    best = rope;
                }
            }
        }
        return best;
    }

    /** The rope whose hook a player looks at. */
    @Nullable
    public static RopeEntity hookAimedAt(Player player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        RopeEntity best = null;
        double least = 0.45;
        for (RopeEntity rope : in(player.level())) {
            Vec3 to = rope.position().add(0, -0.05, 0).subtract(eyes);
            double far = to.dot(look);
            if (far < 0 || far > REACH) continue;
            double beside = to.subtract(look.scale(far)).length();
            if (beside < least) {
                least = beside;
                best = rope;
            }
        }
        return best;
    }

    public static void takeBack(ServerPlayer player, RopeEntity rope) {
        if (!rope.isAlive() || !player.isAlive() || player.isSpectator() || PainBridge.isUnconscious(player)
                || player.getEyePosition().distanceTo(rope.position()) > REACH + 1.5) return;
        HELD.values().removeIf(held -> held == rope);
        RopeItem.giveBack(player, rope.pieces());
        rope.discard();
        player.level().playSound(null, rope.getX(), rope.getY(), rope.getZ(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1, 0.9F);
    }

    /** The player's own game says they hold on to this rope now, or let go (null). */
    public static void hold(ServerPlayer player, @Nullable RopeEntity rope) {
        if (rope != null) {
            Vec3 away = player.position().subtract(rope.position());
            boolean near = away.horizontalDistance() < 3 + rope.length() * 0.8 && away.y < 3 && away.y > -rope.length() - 5;
            if (near && player.isAlive() && !player.isSpectator()) {
                HELD.put(player, rope);
                return;
            }
        }
        HELD.remove(player);
    }

    public static boolean isHolding(Player player) {
        RopeEntity rope = HELD.get(player);
        return rope != null && rope.isAlive() || Ledges.isHanging(player);
    }

    public static void tick(ServerPlayer player) {
        Ledges.tick(player);
        RopeEntity rope = HELD.get(player);
        if (rope == null) return;
        if (!rope.isAlive() || rope.level() != player.level() || !player.isAlive() || PainBridge.isUnconscious(player)) {
            HELD.remove(player);
            return;
        }
        player.resetFallDistance();
    }

    /** A hit can knock a climber off: likelier the harder it is and the weaker their arms are. */
    public static void onHurt(ServerPlayer player, float amount) {
        if (!isHolding(player) || amount <= 0 || player.isCreative()) return;
        float arms = Math.max(PainBridge.armMuscle(player, net.minecraft.world.entity.HumanoidArm.LEFT),
                PainBridge.armMuscle(player, net.minecraft.world.entity.HumanoidArm.RIGHT));
        float chance = Mth.clamp(0.06F + amount * 0.06F + (1 - arms) * 0.25F, 0, 0.9F);
        if (player.getRandom().nextFloat() >= chance) return;
        HELD.remove(player);
        Ledges.drop(player);
        Network.sendSlip(player);
        Ragdolls.collapse(player, 40);
    }
}
