package com.injuryadaptation.rope;

import com.injuryadaptation.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The hook on its way to a block. */
public class ThrownRope extends ThrowableItemProjectile {
    private Vec3 from;

    public ThrownRope(EntityType<? extends ThrownRope> type, Level level) {
        super(type, level);
    }

    ThrownRope(Player player) {
        super(Registry.THROWN_ROPE.get(), player, player.level());
        from = player.getEyePosition();
    }

    @Override
    protected Item getDefaultItem() {
        return Registry.ROPE.get();
    }

    @Override
    protected float getGravity() {
        return 0.015F;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive() && (from == null || position().distanceTo(from) > RopeItem.LONGEST + 1 || tickCount > 80)) miss();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level().isClientSide || !isAlive()) return;
        if (from != null && Ropes.hook(level(), hit, from)) discard();
        else miss();
    }

    /** The rope comes back, unused. */
    private void miss() {
        if (getOwner() instanceof Player player) {
            RopeItem.giveBack(player, 1);
            player.displayClientMessage(Component.translatable("message.injury_adaptation.rope.miss"), true);
        }
        discard();
    }
}
