package com.deeperslate.monster;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.common.ForgeSpawnEggItem;

/** Places the Reacher itself instead of leaving it to the game, says why when that can't work, and what comes out of it stays. */
public class ReacherEgg extends ForgeSpawnEggItem {
    public ReacherEgg(Supplier<? extends EntityType<Reacher>> type, int background, int highlight, Properties properties) {
        super(type, background, highlight, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            if (player != null) player.displayClientMessage(Component.translatable("message.deeperslate.egg_peaceful"), true);
            return InteractionResult.FAIL;
        }
        BlockPos at = context.getClickedPos();
        if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) at = at.relative(context.getClickedFace());
        Reacher reacher = (Reacher) getType(context.getItemInHand().getTag()).create(level);
        if (reacher == null) return InteractionResult.FAIL;
        reacher.moveTo(at.getX() + 0.5, at.getY() + 0.05, at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        reacher.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.SPAWN_EGG, null, context.getItemInHand().getTag());
        reacher.setPersistenceRequired();
        if (context.getItemInHand().hasCustomHoverName()) reacher.setCustomName(context.getItemInHand().getHoverName());
        level.addFreshEntityWithPassengers(reacher);
        reacher.playAmbientSound();
        if (player == null) return InteractionResult.CONSUME;
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        else player.displayClientMessage(Component.translatable("message.deeperslate.egg_creative"), true);
        return InteractionResult.CONSUME;
    }
}
