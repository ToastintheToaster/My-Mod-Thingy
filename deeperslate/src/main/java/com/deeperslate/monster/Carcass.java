package com.deeperslate.monster;

import com.deeperslate.Deeperslate;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The dead Reacher: a handful of points joined by rods that fall, hit the ground and drag each other along. Starts from how it
 * stood when it died, so it collapses out of whatever it was doing. Client side only.
 */
public final class Carcass {
    private static final int CHEST = 0;
    private static final int HIPS = 1;
    private static final int BACK = 2;
    private static final int HEAD = 3;
    private static final int KNEE = 4;
    private static final int FOOT = KNEE + Legs.COUNT;
    private static final int POINTS = FOOT + Legs.COUNT;
    private static final int PASSES = 10;
    private static final double GRAVITY = 0.055;
    private static final double DRAG = 0.975;
    /** Dead spiders pull their legs in. */
    private static final double CURLED = 1.7;
    private static final double FOLDED = 1.15;
    private static final double APART = 0.5;
    private static final int CURLS_FOR = 50;
    private static final int RESTS_AFTER = 80;
    private static final int TIPS_FOR = 25;
    private static final double STANDS = 0.7;
    /** Slower than this, friction holds it. */
    private static final double STICKS = 0.045;
    private static final float[] ATTACHED = {0.25F, 0.6F, 0.92F};

    private final Vec3[] now = new Vec3[POINTS];
    private final Vec3[] old = new Vec3[POINTS];
    private final double spine;
    private final double backToChest;
    private final double backToHips;
    private int quiet;
    private int age;
    private boolean resting;

    Carcass(Reacher reacher, Legs legs) {
        Vec3 centre = reacher.centre();
        Quaternionf frame = Legs.frame(legs.up, reacher.yBodyRot, legs.rear);
        now[CHEST] = centre.add(turned(frame, 0, 0, 0.35));
        now[HIPS] = centre.add(turned(frame, 0, 0, -0.55));
        now[BACK] = centre.add(turned(frame, 0, 0.4, -0.1));
        // One that died before anybody saw it has never moved its legs or its head.
        now[HEAD] = legs.head.distanceTo(centre) < 2.4 ? legs.head : centre.add(turned(frame, 0, 0.1, 1.1));
        Vec3 push = new Vec3(reacher.getX() - reacher.xo, reacher.getY() - reacher.yo, reacher.getZ() - reacher.zo).add(reacher.getDeltaMovement().scale(0.5));
        for (int i = 0; i < Legs.COUNT; i++) {
            Vec3 joint = centre.add(new Vec3(frame.transform(Legs.hip(i).toVector3f())));
            Vec3 foot = legs.legs[i].foot;
            Vec3 out = joint.subtract(centre).multiply(1, 0, 1).normalize();
            if (foot.distanceTo(joint) > Legs.UPPER + Legs.LOWER + 0.3) foot = joint.add(out.scale(1.8)).add(0, -0.4, 0);
            now[KNEE + i] = Legs.knee(joint, foot, legs.up.add(joint.subtract(centre)));
            now[FOOT + i] = foot;
        }
        var random = reacher.getRandom();
        for (int i = 0; i < POINTS; i++) {
            // Every part twitches its own way, the body goes where the blow sent it.
            double wild = i >= KNEE ? 0.16 : 0.03;
            Vec3 speed = push.add((random.nextDouble() - 0.5) * wild, random.nextDouble() * wild, (random.nextDouble() - 0.5) * wild);
            if (speed.length() > 0.6) speed = speed.normalize().scale(0.6);
            old[i] = now[i].subtract(speed);
        }
        spine = now[CHEST].distanceTo(now[HIPS]);
        backToChest = now[BACK].distanceTo(now[CHEST]);
        backToHips = now[BACK].distanceTo(now[HIPS]);
    }

    private static Vec3 turned(Quaternionf frame, double x, double y, double z) {
        return new Vec3(frame.transform(new Vector3f((float) x, (float) y, (float) z)));
    }

    void tick(Reacher reacher) {
        age++;
        if (resting) {
            // Never moves again, unless the ground goes.
            if (reacher.tickCount % 10 != 0 || isSupported(reacher)) return;
            resting = false;
            age = quiet = 0;
        } else if ((quiet > 12 && !stands() || age > RESTS_AFTER) && isSupported(reacher)) {
            resting = true;
            System.arraycopy(now, 0, old, 0, POINTS);
            return;
        }
        Vec3[] before = now.clone();
        for (int i = 0; i < POINTS; i++) {
            Vec3 speed = now[i].subtract(old[i]).scale(DRAG).add(0, -GRAVITY, 0);
            old[i] = now[i];
            now[i] = now[i].add(speed);
        }
        // Nothing holds a knee up any more: it tips over, away from the body.
        for (int i = 0; i < Legs.COUNT; i++) {
            Vec3 middle = now[CHEST].lerp(now[HIPS], ATTACHED[i / 2]);
            if (now[KNEE + i].y - middle.y < STANDS) continue;
            Vec3 side = now[CHEST].subtract(now[HIPS]).multiply(1, 0, 1).normalize();
            double way = age > TIPS_FOR ? 0 : i % 2 == 0 ? 0.05 : -0.05;
            now[KNEE + i] = now[KNEE + i].add(side.z * way, -0.03, -side.x * way);
        }
        for (int pass = 0; pass < PASSES; pass++) {
            rod(CHEST, HIPS, spine, 0.5);
            rod(BACK, CHEST, backToChest, 0.5);
            rod(BACK, HIPS, backToHips, 0.5);
            rod(HEAD, CHEST, 0.85, 0.8);
            for (int i = 0; i < Legs.COUNT; i++) {
                float part = ATTACHED[i / 2];
                Vec3 joint = now[CHEST].lerp(now[HIPS], part);
                Vec3 to = now[KNEE + i].subtract(joint);
                double length = Math.max(0.01, to.length());
                Vec3 fix = to.scale((length - Legs.UPPER) / length);
                now[KNEE + i] = now[KNEE + i].subtract(fix.scale(0.85));
                now[CHEST] = now[CHEST].add(fix.scale(0.15 * (1 - part)));
                now[HIPS] = now[HIPS].add(fix.scale(0.15 * part));
                rod(KNEE + i, FOOT + i, Legs.LOWER, 0.4);
                Vec3 out = now[FOOT + i].subtract(joint);
                double far = out.length();
                if (far > CURLED && pass == 0 && age < CURLS_FOR) {
                    // Pulls at the body just as much as at the foot, or it would drag itself over the ground.
                    Vec3 pull = out.scale(0.02 * (far - CURLED) / far);
                    now[FOOT + i] = now[FOOT + i].subtract(pull);
                    now[CHEST] = now[CHEST].add(pull.scale(0.3 * (1 - part)));
                    now[HIPS] = now[HIPS].add(pull.scale(0.3 * part));
                }
                // Folded, but not into its own belly
                if (far < FOLDED) now[FOOT + i] = now[FOOT + i].add(out.scale(0.3 * (FOLDED - far) / Math.max(0.05, far)));
                for (int j = 0; j < i; j++) {
                    apart(KNEE + i, KNEE + j);
                    apart(FOOT + i, FOOT + j);
                }
            }
            for (int i = 0; i < POINTS; i++) collide(reacher, i, before[i]);
        }
        double moved = 0;
        for (int i = 0; i < POINTS; i++) moved = Math.max(moved, now[i].distanceToSqr(before[i]));
        quiet = moved < 0.0004 ? quiet + 1 : 0;
    }

    private boolean stands() {
        for (int i = 0; i < Legs.COUNT; i++) if (now[KNEE + i].y - now[CHEST].y > STANDS) return true;
        return false;
    }

    private void apart(int a, int b) {
        Vec3 between = now[b].subtract(now[a]);
        double far = between.length();
        if (far > APART || far < 1.0E-4) return;
        Vec3 push = between.scale(0.25 * (APART - far) / far);
        now[a] = now[a].subtract(push);
        now[b] = now[b].add(push);
    }

    private boolean isSupported(Reacher reacher) {
        Vec3 middle = now[CHEST].lerp(now[HIPS], 0.5);
        return reacher.level().clip(new ClipContext(middle, middle.add(0, -0.9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, reacher)).getType() == HitResult.Type.BLOCK;
    }

    /** Share is how much of the correction the first one takes. */
    private void rod(int a, int b, double length, double share) {
        Vec3 between = now[b].subtract(now[a]);
        double far = Math.max(0.01, between.length());
        Vec3 fix = between.scale((far - length) / far);
        now[a] = now[a].add(fix.scale(share));
        now[b] = now[b].subtract(fix.scale(1 - share));
    }

    private void collide(Reacher reacher, int point, Vec3 from) {
        double size = point == CHEST || point == HIPS ? 0.24 : point < KNEE ? 0.16 : 0.07;
        Vec3 way = now[point].subtract(from);
        double length = way.length();
        if (length < 1.0E-5) return;
        BlockHitResult hit = reacher.level().clip(new ClipContext(from, now[point].add(way.scale(size / length)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, reacher));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        if (hit.isInside()) {
            now[point] = from;
            return;
        }
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 left = now[point].subtract(hit.getLocation());
        // What is left of the movement slides along the surface.
        Vec3 slid = left.subtract(normal.scale(left.dot(normal))).scale(0.55);
        double speed = -old[point].vectorTo(now[point]).dot(normal);
        if (speed > 0.25 && point >= KNEE) reacher.level().playLocalSound(from.x, from.y, from.z, Deeperslate.REACHER_STEP.get(), SoundSource.HOSTILE, 0.6F, 0.7F, false);
        Vec3 to = hit.getLocation().add(normal.scale(size));
        BlockHitResult beside = reacher.level().clip(new ClipContext(to, to.add(slid), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, reacher));
        now[point] = beside.getType() == HitResult.Type.BLOCK ? to : to.add(slid);
        // Friction
        Vec3 motion = now[point].subtract(old[point]);
        Vec3 along = motion.subtract(normal.scale(motion.dot(normal)));
        old[point] = along.length() < STICKS ? now[point] : now[point].subtract(along.scale(0.6));
    }

    private Vec3 at(int point, float partial) {
        return old(point).lerp(now[point], partial);
    }

    /** Friction changes the old points, so drawing uses them only as far as they make sense. */
    private Vec3 old(int point) {
        return old[point].distanceToSqr(now[point]) > 4 ? now[point] : old[point];
    }

    /** Where the body's own origin is, as in {@link Legs}. */
    public Vec3 centre(float partial) {
        return at(CHEST, partial).lerp(at(HIPS, partial), 0.39);
    }

    public Quaternionf frame(float partial) {
        Vec3 ahead = at(CHEST, partial).subtract(at(HIPS, partial)).normalize();
        Vec3 up = at(BACK, partial).subtract(centre(partial));
        up = up.subtract(ahead.scale(up.dot(ahead)));
        up = up.lengthSqr() < 1.0E-5 ? new Vec3(0, 1, 0) : up.normalize();
        Vec3 side = up.cross(ahead);
        return new Matrix3f(side.toVector3f(), up.toVector3f(), ahead.toVector3f()).getNormalizedRotation(new Quaternionf());
    }

    public Vec3 head(float partial) {
        return at(HEAD, partial);
    }

    public Vec3 joint(int leg, float partial) {
        return at(CHEST, partial).lerp(at(HIPS, partial), ATTACHED[leg / 2]);
    }

    public Vec3 knee(int leg, float partial) {
        return at(KNEE + leg, partial);
    }

    public Vec3 foot(int leg, float partial) {
        return at(FOOT + leg, partial);
    }

    public boolean isResting() {
        return resting;
    }

    /** How low the whole thing lies, for shadows and tests. */
    public double height(Reacher reacher) {
        double most = -99;
        for (Vec3 point : now) most = Math.max(most, point.y - reacher.getY());
        return Mth.clamp(most, -99, 99);
    }
}
