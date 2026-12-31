package com.injuryadaptation.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Falls, then lies on the ground for a few seconds and fades. */
public class BloodDrop extends TextureSheetParticle {
    private static final int FADES = 20;

    private BloodDrop(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        gravity = 0.7F;
        friction = 0.98F;
        lifetime = 70 + random.nextInt(50);
        quadSize = 0.035F + random.nextFloat() * 0.03F;
        setSize(0.02F, 0.02F);
        float shade = 0.42F + random.nextFloat() * 0.2F;
        setColor(shade, 0.02F, 0.03F);
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround) xd = zd = 0;
        if (level.getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).isEmpty()) alpha = Math.min(1, (lifetime - age) / (float) FADES);
        else remove();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            BloodDrop drop = new BloodDrop(level, x, y, z);
            drop.pickSprite(sprites);
            return drop;
        }
    }
}
