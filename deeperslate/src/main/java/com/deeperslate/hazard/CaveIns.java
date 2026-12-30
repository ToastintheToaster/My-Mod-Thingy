package com.deeperslate.hazard;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import com.deeperslate.Network;
import com.deeperslate.compat.Supports;
import com.deeperslate.world.Depths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Caves that shake and drop rocks: now and then on their own, and sometimes after an explosion. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class CaveIns {
    /** Rock that belongs to a cave, so houses and mines lined with planks don't come down. */
    private static final TagKey<Block> CAVE_ROCK = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "cave_rock"));

    /** Shaking only, so there is time to run. */
    private static final int WARNING = 50;
    private static final int SHORTEST = 200;
    private static final int LONGEST = 320;
    private static final int RADIUS = 11;
    private static final int HIGHEST_ROOF = 80;
    /** In taller caves rocks come out of the dark from this high up. */
    private static final int HIGHEST_DROP = 26;
    private static final int FELT_WITHIN = 48;
    private static final int APART = 64;
    private static final int UNDERGROUND = 50;

    private static final class CaveIn {
        final BlockPos centre;
        final int length;
        int age;

        CaveIn(BlockPos centre, int length) {
            this.centre = centre;
            this.length = length;
        }
    }

    private static final Map<ServerLevel, List<CaveIn>> ACTIVE = new WeakHashMap<>();

    private CaveIns() {}

    public static boolean start(ServerLevel level, BlockPos centre) {
        List<CaveIn> active = ACTIVE.computeIfAbsent(level, l -> new ArrayList<>());
        for (CaveIn other : active) {
            if (other.centre.closerThan(centre, APART)) return false;
        }
        CaveIn caveIn = new CaveIn(centre.immutable(), SHORTEST + level.random.nextInt(LONGEST - SHORTEST));
        active.add(caveIn);
        for (ServerPlayer player : level.players()) {
            double distance = Math.sqrt(player.distanceToSqr(centre.getCenter()));
            if (distance < FELT_WITHIN) Network.shake(player, (float) (1 - distance / FELT_WITHIN * 0.7), caveIn.length);
        }
        return true;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<CaveIn> active = ACTIVE.get(level);
        if (active == null || active.isEmpty()) return;
        for (CaveIn caveIn : active) tick(level, caveIn);
        active.removeIf(caveIn -> caveIn.age > caveIn.length);
    }

    private static void tick(ServerLevel level, CaveIn caveIn) {
        RandomSource random = level.random;
        int age = caveIn.age++;
        if (age % 22 == 0) {
            level.playSound(null, caveIn.centre, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 1.6F, 0.5F);
            level.playSound(null, caveIn.centre, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 3.0F, 0.5F);
        }
        if (age % 2 == 0) trickle(level, around(caveIn.centre, random));
        if (age < WARNING || age > caveIn.length - 30) return;
        if (age % 4 == 0) dropRock(level, caveIn, nearSomeone(level, caveIn.centre, random));
        if (age % 6 == 0) dropRock(level, caveIn, around(caveIn.centre, random));
        for (int i = 0; i < 4; i++) shakeLoose(level, around(caveIn.centre, random));
    }

    private static BlockPos around(BlockPos centre, RandomSource random) {
        return centre.offset(random.nextInt(RADIUS * 2 + 1) - RADIUS, random.nextInt(5) - 1, random.nextInt(RADIUS * 2 + 1) - RADIUS);
    }

    private static BlockPos nearSomeone(ServerLevel level, BlockPos centre, RandomSource random) {
        List<ServerPlayer> near = level.getPlayers(p -> !p.isSpectator() && p.blockPosition().closerThan(centre, RADIUS + 8));
        if (near.isEmpty()) return around(centre, random);
        BlockPos at = near.get(random.nextInt(near.size())).blockPosition();
        return at.offset(random.nextInt(9) - 4, 1, random.nextInt(9) - 4);
    }

    /** The first block above an open spot, or null when the spot is filled in or the roof is too high. */
    private static BlockPos roof(Level level, BlockPos from) {
        if (!level.isLoaded(from) || !level.getBlockState(from).getCollisionShape(level, from).isEmpty()) return null;
        BlockPos.MutableBlockPos pos = from.mutable();
        for (int i = 0; i < HIGHEST_ROOF; i++) {
            pos.move(Direction.UP);
            if (level.isOutsideBuildHeight(pos)) return null;
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return pos.immutable();
        }
        return null;
    }

    private static void trickle(ServerLevel level, BlockPos from) {
        BlockPos roof = roof(level, from);
        if (roof == null) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, level.getBlockState(roof)),
                roof.getX() + 0.5, roof.getY() - 0.1, roof.getZ() + 0.5, 6, 0.4, 0, 0.4, 0);
    }

    private static void dropRock(ServerLevel level, CaveIn caveIn, BlockPos from) {
        BlockPos roof = roof(level, from);
        // Right overhead there is no room for a rock.
        if (roof == null || roof.getY() - from.getY() < 2 || !level.getBlockState(roof).is(CAVE_ROCK) || Supports.holds(level, roof)) return;
        level.addFreshEntity(new FallingRock(level, roof.below().atY(Math.min(roof.getY() - 1, from.getY() + HIGHEST_DROP)), rubble(level.getBlockState(roof), roof.getY()), caveIn.length - caveIn.age + level.random.nextInt(20)));
    }

    private static BlockState rubble(BlockState roof, int y) {
        if (roof.is(BlockTags.ICE)) return Blocks.PACKED_ICE.defaultBlockState();
        ResourceLocation id = roof.getBlock().builtInRegistryHolder().key().location();
        if (id.getNamespace().equals(Deeperslate.ID) || y < Depths.COLD_TOP) return Deeperslate.COBBLED.get().defaultBlockState();
        return (id.getPath().contains("deepslate") || id.getPath().contains("tuff") ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE).defaultBlockState();
    }

    /** Real blocks that were barely holding on: gravel in the roof, stalactites, stalagmites. */
    private static void shakeLoose(ServerLevel level, BlockPos from) {
        BlockPos roof = roof(level, from);
        if (roof != null && !Supports.holds(level, roof)) {
            BlockState state = level.getBlockState(roof);
            if (state.getBlock() instanceof FallingBlock && !state.is(BlockTags.ANVIL)) {
                FallingBlockEntity.fall(level, roof, state).setHurtsEntities(HeavyGravelBlock.DAMAGE_PER_BLOCK, HeavyGravelBlock.MOST_DAMAGE);
            } else if (SpikeBlock.isHanging(state)) {
                BlockPos top = roof;
                while (SpikeBlock.isHanging(level.getBlockState(top.above()))) top = top.above();
                SpikeBlock.drop(level, top);
            } else if (state.is(Blocks.POINTED_DRIPSTONE) && state.getValue(PointedDripstoneBlock.TIP_DIRECTION) == Direction.DOWN) {
                FallingBlockEntity.fall(level, roof, state).setHurtsEntities(2, 20);
            }
        }
        BlockPos.MutableBlockPos floor = from.mutable();
        for (int i = 0; i < 6 && level.getBlockState(floor).isAir(); i++) floor.move(Direction.DOWN);
        BlockState standing = level.getBlockState(floor);
        if (standing.getBlock() instanceof SpikeBlock && !SpikeBlock.isHanging(standing) && level.random.nextInt(4) == 0) {
            level.destroyBlock(floor, true);
        }
    }

    private static boolean inCave(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD || pos.getY() > UNDERGROUND || level.getBrightness(LightLayer.SKY, pos) > 0) return false;
        // One odd block overhead shouldn't matter, so look around a little.
        for (int x = -4; x <= 4; x += 4) {
            for (int z = -4; z <= 4; z += 4) {
                BlockPos roof = roof(level, pos.offset(x, 1, z));
                if (roof != null && level.getBlockState(roof).is(CAVE_ROCK)) return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Config.CAVE_INS.get()) return;
        Entity source = event.getExplosion().getDirectSourceEntity();
        if (!(source instanceof Creeper || source instanceof PrimedTnt || source instanceof MinecartTNT)) return;
        BlockPos at = BlockPos.containing(event.getExplosion().getPosition()).above();
        if (level.random.nextDouble() < Config.EXPLOSION_CHANCE.get() && inCave(level, at)) start(level, at);
    }

    static void afterGas(ServerLevel level, BlockPos at) {
        if (Config.CAVE_INS.get() && level.random.nextDouble() < Config.GAS_CAVE_IN_CHANCE.get() && inCave(level, at)) start(level, at);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        int minutes = Config.RANDOM_MINUTES.get();
        if (!Config.CAVE_INS.get() || minutes == 0 || player.isCreative() || player.isSpectator()) return;
        // The deeper, the less stable.
        double chance = 1.0 / (minutes * 60) * (player.getY() < Depths.COLD_TOP ? 1.5 : 1);
        if (player.getRandom().nextDouble() < chance && inCave(player.serverLevel(), player.blockPosition().above())) {
            start(player.serverLevel(), player.blockPosition().above());
        }
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }
}
