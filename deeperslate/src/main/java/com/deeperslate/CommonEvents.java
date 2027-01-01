package com.deeperslate;

import com.deeperslate.hazard.HeavyGravelBlock;
import com.deeperslate.hazard.SnuffedLights;
import com.deeperslate.hazard.SpikeBlock;
import com.deeperslate.world.Depths;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class CommonEvents {
    /** Can't be broken at all without the right tool, instead of just slowly. */
    private static final TagKey<Block> UNYIELDING = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "unyielding"));
    private static final TagKey<Block> WARM = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "warm"));
    private static final int WARMTH_RANGE = 4;

    private CommonEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void breakSpeed(PlayerEvent.BreakSpeed event) {
        if (tooHard(event.getEntity(), event.getState())) event.setNewSpeed(0);
    }

    @SubscribeEvent
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (event.getLevel().isClientSide && !player.isCreative() && tooHard(player, event.getLevel().getBlockState(event.getPos()))) {
            player.displayClientMessage(Component.translatable("message.deeperslate.too_hard"), true);
        }
    }

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level && level.getGameTime() % 20 == 0) SnuffedLights.of(level).restoreSome(level);
    }

    /** Also when another mod, such as MineCollapse, lets it fall. */
    @SubscribeEvent
    public static void onFall(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof FallingBlockEntity falling)) return;
        Block block = falling.getBlockState().getBlock();
        if (block instanceof SpikeBlock || !ForgeRegistries.BLOCKS.getKey(block).getNamespace().equals(Deeperslate.ID)) return;
        falling.setHurtsEntities(HeavyGravelBlock.DAMAGE_PER_BLOCK, HeavyGravelBlock.MOST_DAMAGE);
    }

    private static boolean tooHard(Player player, BlockState state) {
        return state.is(UNYIELDING) && !player.hasCorrectToolForDrops(state);
    }

    /** Without Prototype: Pain's body temperature, the cold works like powder snow: leather armor protects, fire warms. */
    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (hasBodyTemperature() || player.isCreative() || player.isSpectator() || !player.canFreeze()) return;
        float chill = Depths.chill(player);
        if (chill <= 0) return;
        if (player.tickCount % 20 == 0) player.getPersistentData().putBoolean("DeeperslateWarm", nearWarmth(player));
        if (player.getPersistentData().getBoolean("DeeperslateWarm")) return;
        // The game thaws 2 ticks' worth each tick, so 3 is a slow net gain: about 14 to 28 seconds until it hurts.
        int gain = 2 + (player.tickCount % Math.max(2, Math.round(4 - 2 * chill)) == 0 ? 1 : 0);
        player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 2, player.getTicksFrozen() + gain));
    }

    /** Injury Adaptation reads the cold itself from 0.5.0 on. */
    private static boolean hasBodyTemperature() {
        return ModList.get().getModContainerById("injury_adaptation")
                .map(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion("0.5.0")) >= 0).orElse(false);
    }

    private static boolean nearWarmth(Player player) {
        BlockPos at = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-WARMTH_RANGE, -2, -WARMTH_RANGE), at.offset(WARMTH_RANGE, 2, WARMTH_RANGE))) {
            BlockState state = player.level().getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) return true;
            if (state.is(WARM) && (!state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT))) return true;
        }
        return false;
    }
}
