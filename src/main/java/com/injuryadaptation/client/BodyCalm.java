package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollManager;
import com.raiiiden.ragdollified.physics.PhysicsBody;
import javax.vecmath.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * How much one limp body may still move. Right after death it may be thrown, in the air it may fall, and on the ground it only
 * slumps and comes to rest. Runs on the physics thread. Speeds are in blocks and radians a second.
 */
public final class BodyCalm {
    private static final int FREE_FOR = 10;
    private static final float FALLS = 1.6F;
    private static final float ON_GROUND = 2.2F;
    private static final float TURNS_ON_GROUND = 2.5F;
    private static final float LOSES = 0.82F;
    /** Arms and legs compared to the chest, in the air. */
    private static final float FLAILS = 5;
    private static final float TURNS_IN_AIR = 5;
    private static final float DRIFTS = 0.9F;

    /** From a blow, and from an explosion, which is recognised by being much faster. */
    private static final float KNOCKED = 6;
    private static final float BLASTED = 14;
    private static final float BLAST = 16;
    private static final int TRIES = 6;

    /** Where the chest last was with air around it. */
    private Vector3f open;
    private boolean blasted;
    private int buried;
    private int rescued;
    private final BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();
    private final Vector3f torso = new Vector3f();
    private final Vector3f speed = new Vector3f();

    public void tick(ClientRagdoll body) {
        if (!SoundConfig.STILL_BODIES.get() || !body.isActivelySimulating() || body.ragdollParts.isEmpty()
                || ClientRagdollManager.isDragging(body.getOriginalEntityId())) return;
        if (keepOutOfTheGround(body)) return;
        boolean fresh = body.getTicksExisted() < FREE_FOR;
        body.ragdollParts.get(0).getLinearVelocity(torso);
        if (fresh && !body.isPlayer()) {
            blasted |= torso.length() > BLAST;
            limit(torso, blasted ? BLASTED : KNOCKED);
        }
        boolean air = fresh || Math.abs(torso.y) > FALLS;
        // Someone who was thrown keeps flying.
        float drift = air && !fresh && !body.isPlayer() ? DRIFTS : 1;
        for (PhysicsBody part : body.ragdollParts) {
            part.getLinearVelocity(speed);
            if (air) {
                speed.sub(torso);
                limit(speed, fresh ? FLAILS * 1.4F : FLAILS);
                speed.x += torso.x * drift;
                speed.y += torso.y;
                speed.z += torso.z * drift;
            } else {
                float down = Math.min(0, speed.y);
                speed.scale(LOSES);
                // Gravity is not what makes them fling about.
                speed.y = Math.min(speed.y, down);
                limit(speed, ON_GROUND);
            }
            part.setLinearVelocity(speed);
            part.getAngularVelocity(speed);
            if (!air) speed.scale(LOSES);
            limit(speed, air ? TURNS_IN_AIR : TURNS_ON_GROUND);
            part.setAngularVelocity(speed);
        }
    }

    /** On uneven ground the physics sometimes push a body into the floor, and it would fall out of the world from there. */
    private boolean keepOutOfTheGround(ClientRagdoll body) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return false;
        PhysicsBody chest = body.ragdollParts.get(0);
        chest.getPosition(torso);
        spot.set(Mth.floor(torso.x), Mth.floor(torso.y), Mth.floor(torso.z));
        if (!level.isLoaded(spot)) return false;
        if (!level.getBlockState(spot).isCollisionShapeFullBlock(level, spot)) {
            buried = 0;
            if (open == null) open = new Vector3f();
            open.set(torso);
            return false;
        }
        if (open == null || ++buried < 2) return false;
        // Back to where it came in, and the last time for good.
        boolean back = rescued < TRIES;
        if (back) rescued++;
        Vector3f way = new Vector3f(open.x - torso.x, open.y - torso.y + 0.05F, open.z - torso.z);
        speed.set(0, 0, 0);
        for (PhysicsBody part : body.ragdollParts) {
            part.translate(way);
            part.setLinearVelocity(speed);
            part.setAngularVelocity(speed);
        }
        buried = back ? 0 : 1;
        if (!back) body.forceSettle();
        return true;
    }

    private static void limit(Vector3f speed, float most) {
        float length = speed.length();
        if (length > most) speed.scale(most / length);
    }
}
