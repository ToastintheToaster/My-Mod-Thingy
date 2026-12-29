package com.injuryadaptation;

import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Ledge {
    /** Height of a ledge in front of the player that has room to stand on, if it is min to max above their feet. */
    public static OptionalDouble find(Player player, double min, double max) {
        Direction facing = player.getDirection();
        double reach = player.getBbWidth() / 2 + 0.35;
        double x = player.getX() + facing.getStepX() * reach;
        double z = player.getZ() + facing.getStepZ() * reach;
        double feet = player.getY();
        for (int y = Mth.floor(feet + max); y >= Mth.floor(feet + min) - 1; y--) {
            BlockPos pos = BlockPos.containing(x, y, z);
            VoxelShape shape = player.level().getBlockState(pos)
                    .getCollisionShape(player.level(), pos, CollisionContext.of(player));
            if (shape.isEmpty()) continue;
            double top = y + shape.max(Direction.Axis.Y);
            double height = top - feet;
            if (height < min || height > max) continue;
            AABB landing = player.getDimensions(Pose.CROUCHING).makeBoundingBox(x, top + 0.01, z);
            AABB rise = player.getBoundingBox().expandTowards(0, height, 0).deflate(0.01, 0, 0.01);
            if (player.level().noCollision(player, landing) && player.level().noCollision(player, rise)) {
                return OptionalDouble.of(top);
            }
        }
        return OptionalDouble.empty();
    }

    private Ledge() {}
}
