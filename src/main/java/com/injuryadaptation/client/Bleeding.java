package com.injuryadaptation.client;

import com.injuryadaptation.Registry;
import com.injuryadaptation.look.Look;
import com.raiiiden.ragdollified.RagdollPart;
import com.raiiiden.ragdollified.RagdollTransform;
import com.raiiiden.ragdollified.client.ClientDetachedLimb;
import com.raiiiden.ragdollified.client.ClientDetachedLimbManager;
import com.raiiiden.ragdollified.client.ClientRagdoll;
import com.raiiiden.ragdollified.client.ClientRagdollManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Blood that runs out of bodies and out of the parts they lost, wherever the physics take them. Loaded only with Ragdollified. */
final class Bleeding {
    private static final int GUSHES = 70;
    private static final int RUNS = 260;

    private Bleeding() {}

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        for (ClientRagdoll body : ClientRagdollManager.getAll()) {
            int age = body.getTicksExisted();
            if (!body.isPlayer()) continue;
            Look look = WoundedBodies.watch(body);
            if (look == null || age > RUNS) continue;
            RagdollTransform torso = body.getTransform(RagdollPart.TORSO);
            if (torso == null) continue;
            if (look.isRaw(Look.HEAD)) pour(level, torso, 0, 0.38F, 0, age, 1);
            if (look.isRaw(Look.LEFT_ARM)) pour(level, torso, 0.25F, 0.28F, 0, age, 0.45F);
            if (look.isRaw(Look.RIGHT_ARM)) pour(level, torso, -0.25F, 0.28F, 0, age, 0.45F);
            if (look.isRaw(Look.LEFT_LEG)) pour(level, torso, 0.12F, -0.38F, 0, age, 0.45F);
            if (look.isRaw(Look.RIGHT_LEG)) pour(level, torso, -0.12F, -0.38F, 0, age, 0.45F);
        }
        for (ClientDetachedLimb limb : ClientDetachedLimbManager.getAll()) {
            int age = limb.getTicksExisted();
            if (!limb.isPlayer() || age > RUNS || limb.getSnapshot() == null) continue;
            RagdollTransform at = limb.getSmoothedTransform();
            if (at == null) continue;
            boolean head = limb.getPart() == RagdollPart.HEAD;
            pour(level, at, 0, head ? -0.2F : 0.34F, 0, age, head ? 0.8F : 0.4F);
        }
    }

    private static void pour(ClientLevel level, RagdollTransform part, float x, float y, float z, int age, float amount) {
        RandomSource random = level.random;
        float flow = amount * (age < GUSHES ? 5 : 1.1F * (1 - (age - GUSHES) / (float) (RUNS - GUSHES)));
        int drops = (int) flow + (random.nextFloat() < flow - (int) flow ? 1 : 0);
        Vector3f at = new Quaternionf(part.rotation.x, part.rotation.y, part.rotation.z, part.rotation.w).transform(new Vector3f(x, y, z))
                .add(part.position.x, part.position.y, part.position.z);
        for (int i = 0; i < drops; i++) {
            Particle drop = Minecraft.getInstance().particleEngine.createParticle(Registry.BLOOD_DROP.get(), at.x + random.nextGaussian() * 0.09,
                    at.y + random.nextGaussian() * 0.05, at.z + random.nextGaussian() * 0.09, 0, 0, 0);
            if (drop == null || random.nextInt(3) != 0) continue;
            // Some of it stays there as a puddle.
            drop.setLifetime(900 + random.nextInt(600));
            drop.scale(2 + random.nextFloat() * 1.6F);
        }
    }
}
