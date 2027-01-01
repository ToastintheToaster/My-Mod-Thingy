package com.deeperslate.monster;

import com.deeperslate.Deeperslate;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Reacher's legs. None of this is a recorded animation: every foot looks for its own hold on whatever is near, floor, wall
 * or ceiling, stays there while the body moves on, and steps once it is left too far behind. Only the client needs it.
 */
public final class Legs {
    public static final int COUNT = 6;
    public static final double UPPER = 1.75;
    public static final double LOWER = 2.0;
    private static final double LONGEST = UPPER + LOWER - 0.15;
    /** From straight ahead, in degrees; left legs are even, right legs odd. */
    private static final double[] ANGLES = {38, 92, 145};
    private static final double SPREAD = 2.1;
    private static final double LEFT_BEHIND = 1.15;
    private static final int STEP_TICKS = 4;

    public static final class Leg {
        public Vec3 foot = Vec3.ZERO;
        public Vec3 oldFoot = Vec3.ZERO;
        /** Away from the surface it stands on. */
        public Vec3 away = new Vec3(0, 1, 0);
        private Vec3 from = Vec3.ZERO;
        private Vec3 to = Vec3.ZERO;
        private int step = -1;
        private boolean holds;
    }

    private record Hold(Vec3 at, Vec3 away) {}

    public final Leg[] legs = new Leg[COUNT];
    /** Which way is up for the body: away from where most feet stand. */
    public Vec3 up = new Vec3(0, 1, 0);
    public Vec3 oldUp = up;
    private boolean placed;

    public Legs() {
        for (int i = 0; i < COUNT; i++) legs[i] = new Leg();
    }

    /** Where a leg leaves the body, in its own space: x to the left, z ahead. */
    public static Vec3 hip(int leg) {
        double angle = Math.toRadians(ANGLES[leg / 2]);
        return new Vec3((leg % 2 == 0 ? 1 : -1) * Math.sin(angle) * 0.3, 0.05, Math.cos(angle) * 0.42);
    }

    private static Vec3 way(Reacher body, int leg) {
        double angle = Math.toRadians(-body.yBodyRot + (leg % 2 == 0 ? 1 : -1) * ANGLES[leg / 2]);
        return new Vec3(Math.sin(angle), 0, Math.cos(angle));
    }

    void tick(Reacher body) {
        Vec3 centre = body.centre();
        Vec3 moving = new Vec3(body.getX() - body.xo, body.getY() - body.yo, body.getZ() - body.zo);
        boolean busy = body.isHolding() || body.isReaching();
        for (int i = 0; i < COUNT; i++) {
            Leg leg = legs[i];
            leg.oldFoot = leg.foot;
            if (busy && i < 2) {
                arm(body, leg, i, centre);
                continue;
            }
            Hold hold = find(body, centre, way(body, i), moving);
            if (!placed) {
                leg.foot = leg.oldFoot = hold.at;
                leg.away = hold.away;
                continue;
            }
            if (leg.step >= 0) {
                leg.step++;
                double part = leg.step / (double) STEP_TICKS;
                // The goal keeps moving while the foot is in the air.
                leg.to = leg.to.lerp(hold.at, 0.3);
                leg.foot = leg.from.lerp(leg.to, part).add(leg.away.scale(Math.sin(part * Math.PI) * 0.65));
                if (leg.step >= STEP_TICKS) {
                    leg.step = -1;
                    leg.foot = leg.to;
                    if (leg.holds) click(body, leg);
                }
                continue;
            }
            double behind = leg.foot.distanceTo(hold.at);
            boolean urgent = leg.foot.distanceTo(centre) > LONGEST || behind > LEFT_BEHIND * 2.2;
            if (behind > LEFT_BEHIND && (urgent || othersStand(i)) || urgent) {
                leg.step = 0;
                leg.from = leg.foot;
                leg.to = hold.at;
                leg.holds = hold.away.lengthSqr() > 0;
                leg.away = leg.holds ? hold.away : new Vec3(0, 1, 0);
            }
        }
        placed = true;
        Vec3 average = Vec3.ZERO;
        for (int i = busy ? 2 : 0; i < COUNT; i++) average = average.add(legs[i].away);
        oldUp = up;
        Vec3 goal = average.lengthSqr() < 0.01 ? new Vec3(0, 1, 0) : average.normalize();
        up = up.lerp(goal, 0.14);
        if (up.lengthSqr() < 0.02) up = new Vec3(0.3, 0.5, 0.2);
        up = up.normalize();
    }

    /** Like a real crawler: three legs hold while the other three may step. */
    private boolean othersStand(int leg) {
        for (int i = 0; i < COUNT; i++) if (group(i) != group(leg) && legs[i].step >= 0) return false;
        return true;
    }

    private static int group(int leg) {
        return (leg / 2 + leg % 2) % 2;
    }

    /** The front two are also its arms. */
    private static void arm(Reacher body, Leg leg, int side, Vec3 centre) {
        Vec3 ahead = Vec3.directionFromRotation(0, body.yBodyRot);
        Vec3 across = new Vec3(ahead.z, 0, -ahead.x).scale(side == 0 ? 1 : -1);
        Vec3 goal;
        if (body.isHolding() && body.getFirstPassenger() != null) {
            Entity caught = body.getFirstPassenger();
            goal = caught.position().add(0, caught.getBbHeight() * 0.62, 0).add(across.scale(caught.getBbWidth() * 0.5));
        } else {
            double raised = Math.min(1, body.reachingFor() / 8.0);
            goal = centre.add(ahead.scale(1.2 + 0.5 * raised)).add(0, 0.4 + 1.3 * raised, 0).add(across.scale(1.1));
        }
        leg.step = -1;
        leg.away = new Vec3(0, 1, 0);
        leg.foot = leg.foot.lerp(goal, body.isHolding() ? 0.6 : 0.35);
    }

    private static Hold find(Reacher body, Vec3 centre, Vec3 way, Vec3 moving) {
        Vec3 wanted = centre.add(way.scale(SPREAD)).add(moving.scale(7));
        BlockHitResult wall = cast(body, centre, centre.add(way.scale(SPREAD + 0.9)));
        boolean blocked = wall.getType() == HitResult.Type.BLOCK;
        // Just in front of the wall, or as far out as the leg would like to stand.
        Vec3 out = blocked ? wall.getLocation().subtract(way.scale(0.25)) : wanted.subtract(0, wanted.y - centre.y, 0);
        Hold best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            BlockHitResult hit = i == 0 ? cast(body, out, out.subtract(0, 3.1, 0)) : i == 1 ? wall : cast(body, out, out.add(0, 3.1, 0));
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            Vec3 at = hit.getLocation();
            double distance = at.distanceTo(centre);
            if (distance > LONGEST) continue;
            // Floors first, then walls, then ceilings.
            double cost = distance + i * 0.55;
            if (cost < least) {
                least = cost;
                best = new Hold(at, Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
            }
        }
        // Nothing to hold on to: the leg dangles.
        return best != null ? best : new Hold(centre.add(way.scale(1.3)).subtract(0, 1.5, 0), Vec3.ZERO);
    }

    private static BlockHitResult cast(Reacher body, Vec3 from, Vec3 to) {
        return body.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
    }

    private static void click(Reacher body, Leg leg) {
        float volume = body.isHunting() ? 0.5F : 0.28F;
        body.level().playLocalSound(leg.foot.x, leg.foot.y, leg.foot.z, Deeperslate.REACHER_STEP.get(), SoundSource.HOSTILE, volume,
                0.8F + body.getRandom().nextFloat() * 0.45F, false);
    }

    /** The joint between the hip and the foot, bent away from the surface. */
    public static Vec3 knee(Vec3 hip, Vec3 foot, Vec3 bend) {
        Vec3 along = foot.subtract(hip);
        double distance = Mth.clamp(along.length(), 0.1, UPPER + LOWER - 0.001);
        Vec3 direction = along.normalize();
        double up = (UPPER * UPPER - LOWER * LOWER + distance * distance) / (2 * distance);
        double out = Math.sqrt(Math.max(0, UPPER * UPPER - up * up));
        Vec3 side = bend.subtract(direction.scale(bend.dot(direction)));
        if (side.lengthSqr() < 1.0E-4) side = new Vec3(direction.z, 0.1, -direction.x);
        return hip.add(direction.scale(up)).add(side.normalize().scale(out));
    }
}
