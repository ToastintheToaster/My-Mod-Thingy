package com.deeperslate.hazard;

import com.deeperslate.Config;
import com.deeperslate.Deeperslate;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** What cave gas does to those who breathe it, and what sets it off. */
@Mod.EventBusSubscriber(modid = Deeperslate.ID)
public final class Gas {
    private static final TagKey<Block> FLAMES = TagKey.create(Registries.BLOCK, new ResourceLocation(Deeperslate.ID, "flames"));
    private static final TagKey<Item> FLAME_ITEMS = TagKey.create(Registries.ITEM, new ResourceLocation(Deeperslate.ID, "flames"));
    private static final TagKey<EntityType<?>> FIERY = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation(Deeperslate.ID, "fiery"));
    private static final int MOST_GAS = 500;
    private static final double BLOCKS_BROKEN_WITHIN = 1.9;

    private Gas() {}

    /** Open air that gas can flow into. */
    static boolean isFree(BlockState state) {
        return state.isAir() && !state.is(Deeperslate.GAS.get());
    }

    static boolean isFlame(BlockState state) {
        return state.is(FLAMES) && (!state.hasProperty(BlockStateProperties.LIT) || state.getValue(BlockStateProperties.LIT));
    }

    static boolean setsAlight(Entity entity) {
        if (entity instanceof ItemEntity item) return item.getItem().is(FLAME_ITEMS) || entity.isOnFire();
        return entity.isOnFire() || entity.getType().is(FIERY) || isBullet(entity);
    }

    private static boolean isBullet(Entity entity) {
        return entity instanceof Projectile && ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()).getNamespace().equals("flintnpowder");
    }

    /** Whether someone's head is in the gas. Injury Adaptation calls this from 0.7.0 on. */
    public static boolean isBreathing(Entity entity) {
        return entity.level().getBlockState(BlockPos.containing(entity.getEyePosition())).is(Deeperslate.GAS.get());
    }

    /** Burns all the gas connected to this spot at once. */
    public static void ignite(ServerLevel level, BlockPos from) {
        Set<BlockPos> cloud = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        if (level.getBlockState(from).is(Deeperslate.GAS.get())) {
            cloud.add(from.immutable());
            open.add(from.immutable());
        }
        while (!open.isEmpty() && cloud.size() < MOST_GAS) {
            BlockPos at = open.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (level.isLoaded(next) && level.getBlockState(next).is(Deeperslate.GAS.get()) && cloud.add(next)) open.add(next);
            }
        }
        if (cloud.isEmpty()) return;
        Vec3 middle = Vec3.ZERO;
        AABB area = new AABB(from);
        for (BlockPos pos : cloud) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            middle = middle.add(pos.getCenter());
            area = area.minmax(new AABB(pos));
            if (level.random.nextInt(3) == 0) level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.05);
            if (level.random.nextInt(10) == 0) level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        }
        for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (cloud.contains(caught.blockPosition()) || cloud.contains(BlockPos.containing(caught.getEyePosition()))) caught.setSecondsOnFire(4);
        }
        Vec3 average = middle.scale(1.0 / cloud.size());
        Vec3 centre = cloud.stream().map(BlockPos::getCenter).min((a, b) -> Double.compare(a.distanceToSqr(average), b.distanceToSqr(average))).get();
        level.explode(null, null, new FewBlocks(centre), centre.x, centre.y, centre.z,
                Mth.clamp(1.8F + cloud.size() / 70.0F, 1.8F, 4.0F), false, Level.ExplosionInteraction.BLOCK);
        CaveIns.afterGas(level, BlockPos.containing(centre));
    }

    /** All the force of a blast, but only the rock right beside it breaks. */
    private static final class FewBlocks extends ExplosionDamageCalculator {
        private final Vec3 centre;

        FewBlocks(Vec3 centre) {
            this.centre = centre;
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return pos.getCenter().distanceToSqr(centre) < BLOCKS_BROKEN_WITHIN * BLOCKS_BROKEN_WITHIN;
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (BlockPos pos : event.getAffectedBlocks()) {
            if (level.getBlockState(pos).is(Deeperslate.GAS.get())) later(level, pos.immutable());
        }
    }

    /** The muzzle flash of a gun fired in the gas. */
    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isBullet(event.getEntity())) return;
        BlockPos pos = event.getEntity().blockPosition();
        if (level.isLoaded(pos) && level.getBlockState(pos).is(Deeperslate.GAS.get())) later(level, pos);
    }

    private static void later(ServerLevel level, BlockPos pos) {
        level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> ignite(level, pos)));
    }

    /** Without Injury Adaptation, gas simply hurts and dizzies. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 30 != 0) return;
        if (player.isCreative() || player.isSpectator() || handledElsewhere() || !isBreathing(player)) return;
        player.hurt(player.damageSources().magic(), 1.5F);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, true, false));
    }

    private static boolean handledElsewhere() {
        return ModList.get().getModContainerById("injury_adaptation")
                .map(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion("0.7.0")) >= 0).orElse(false);
    }
}
