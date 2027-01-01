package com.injuryadaptation.client;

import com.injuryadaptation.client.sound.SoundConfig;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollManager;
import com.raiiiden.ragdollified.physics.PhysicsBody;
import javax.vecmath.Vector3f;

/**
 * How much one limp body may still move. Right after death anything goes, in the air it may fall, and on the ground it only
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
    private static final float DRIFTS = 0.93F;

    private final Vector3f torso = new Vector3f();
    private final Vector3f speed = new Vector3f();

    public void tick(ClientRagdoll body) {
        if (!SoundConfig.STILL_BODIES.get() || body.getTicksExisted() < FREE_FOR || !body.isActivelySimulating() || body.ragdollParts.isEmpty()
                || ClientRagdollManager.isDragging(body.getOriginalEntityId())) return;
        body.ragdollParts.get(0).getLinearVelocity(torso);
        boolean air = Math.abs(torso.y) > FALLS;
        // Someone who was thrown keeps flying.
        float drift = air && !body.isPlayer() ? DRIFTS : 1;
        for (PhysicsBody part : body.ragdollParts) {
            part.getLinearVelocity(speed);
            if (air) {
                speed.sub(torso);
                limit(speed, FLAILS);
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

    private static void limit(Vector3f speed, float most) {
        float length = speed.length();
        if (length > most) speed.scale(most / length);
    }
}
