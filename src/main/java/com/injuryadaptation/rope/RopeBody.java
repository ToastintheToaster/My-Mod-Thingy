package com.injuryadaptation.rope;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The swinging of one rope: a chain of points half a block apart, hanging from the first. Client side only. */
public final class RopeBody {
    public static final float LINK = 0.5F;
    private static final double GRAVITY = 0.055;
    private static final double DRAG = 0.965;
    private static final int STIFFNESS = 14;

    private Vec3[] now = {};
    private Vec3[] old = {};
    private float length;
    private int age;

    public int points() {
        return now.length;
    }

    public float length() {
        return length;
    }

    public Vec3 at(int point, float partialTick) {
        return old[point].lerp(now[point], partialTick);
    }

    /** The spot this many blocks along the rope. */
    public Vec3 along(float distance) {
        if (now.length == 0) return Vec3.ZERO;
        float at = Mth.clamp(distance / link(), 0, now.length - 1);
        int i = Math.min((int) at, now.length - 2);
        return i < 0 ? now[0] : now[i].lerp(now[i + 1], at - i);
    }

    public Vec3 speed(float distance) {
        if (now.length == 0) return Vec3.ZERO;
        int i = Mth.clamp(Math.round(distance / link()), 0, now.length - 1);
        return now[i].subtract(old[i]);
    }

    private float link() {
        return now.length < 2 ? LINK : length / (now.length - 1);
    }

    /** Pushes the rope around one spot, as a climber does. */
    public void push(float distance, Vec3 force) {
        int middle = Math.round(distance / link());
        for (int i = Math.max(1, middle - 2); i <= Math.min(now.length - 1, middle + 2); i++) {
            now[i] = now[i].add(force.scale(1 - Math.abs(i - middle) * 0.3));
        }
    }

    /** The end closest to a point, as a distance along the rope, or -1 when none is within reach. */
    public float closest(Vec3 to, double reach) {
        float best = -1;
        double nearest = reach * reach;
        for (int i = 0; i + 1 < now.length; i++) {
            Vec3 part = now[i + 1].subtract(now[i]);
            double t = Mth.clamp(to.subtract(now[i]).dot(part) / Math.max(1.0E-6, part.lengthSqr()), 0, 1);
            double distance = now[i].add(part.scale(t)).distanceToSqr(to);
            if (distance < nearest) {
                nearest = distance;
                best = (float) (i + t) * link();
            }
        }
        return best;
    }

    /** One tick. Wind goes from 0, a draught, to 1, a blizzard; long ropes catch more of it. */
    public void tick(Level level, Vec3 anchor, float newLength, float wind) {
        length = Math.max(LINK, newLength);
        int count = Mth.ceil(length / LINK) + 1;
        if (count != now.length) resize(anchor, count);
        age++;
        double way = level.getGameTime() / 700.0 + anchor.x * 0.7 + anchor.z;
        double strength = (0.0016 + wind * 0.02) * (0.35 + Math.min(3, length / 16));
        for (int i = 1; i < count; i++) {
            double gust = 0.55 + 0.45 * Math.sin(age * 0.045 + i * 0.09) + 0.35 * Math.sin(age * 0.021 + anchor.x);
            Vec3 moved = now[i].subtract(old[i]).scale(DRAG);
            old[i] = now[i];
            now[i] = now[i].add(moved.x + Math.cos(way) * strength * gust, moved.y - GRAVITY, moved.z + Math.sin(way) * strength * gust);
        }
        old[0] = now[0] = anchor;
        double link = link();
        for (int pass = 0; pass < STIFFNESS; pass++) {
            for (int i = 1; i < count; i++) {
                Vec3 between = now[i].subtract(now[i - 1]);
                double far = between.length();
                if (far < 1.0E-6) continue;
                Vec3 fix = between.scale((far - link) / far);
                if (i == 1) {
                    now[i] = now[i].subtract(fix);
                } else {
                    now[i] = now[i].subtract(fix.scale(0.5));
                    now[i - 1] = now[i - 1].add(fix.scale(0.5));
                }
            }
            now[0] = anchor;
        }
        for (int i = 1; i < count; i++) {
            if (!isSolid(level, now[i])) continue;
            // Slide along the wall if that is free, or stay where it was.
            Vec3 down = new Vec3(old[i].x, now[i].y, old[i].z);
            now[i] = isSolid(level, down) ? old[i] : down;
        }
    }

    private void resize(Vec3 anchor, int count) {
        Vec3[] newNow = new Vec3[count];
        Vec3[] newOld = new Vec3[count];
        for (int i = 0; i < count; i++) {
            if (i < now.length) {
                newNow[i] = now[i];
                newOld[i] = old[i];
            } else {
                newNow[i] = newOld[i] = i == 0 ? anchor : newNow[i - 1].add(0.001 * (i % 3 - 1), -0.1, 0.001 * (i % 2));
            }
        }
        now = newNow;
        old = newOld;
    }

    static boolean isSolid(Level level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.bounds().contains(at.x - pos.getX(), at.y - pos.getY(), at.z - pos.getZ());
    }
}
