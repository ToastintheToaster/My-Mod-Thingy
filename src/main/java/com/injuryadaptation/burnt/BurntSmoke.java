package com.injuryadaptation.burnt;

import com.injuryadaptation.Config;
import com.injuryadaptation.compat.CaveGas;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/**
 * Whether a player is breathing BURNT's smoke. "Burnt + Additions" tracks smoke clouds, but they
 * drift up through roofs, and plain "Burnt" only draws smoke. So smoke is also estimated from the
 * burning blocks nearby.
 */
public final class BurntSmoke {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String BASE = "burnt";
    private static final String ADDITIONS = "burnt_additions";

    public static final ResourceKey<DamageType> SMOKE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(ADDITIONS, "smoke_inhalation"));
    private static final TagKey<Block> ON_FIRE = TagKey.create(Registries.BLOCK, new ResourceLocation(BASE, "on_fire"));
    private static final TagKey<Item> MASKS =
            TagKey.create(Registries.ITEM, new ResourceLocation(ADDITIONS, "breathing_equipment"));
    private static final TagKey<Item> FORGE_MASKS =
            TagKey.create(Registries.ITEM, new ResourceLocation("forge", "breathing_equipment"));

    /** Thinner smoke than this at head height is still breathable. */
    private static final double CHOKING_DENSITY = 0.3;
    private static final double CHOKING_ESTIMATE = 1.5;

    private static final Pattern CLEAN_FLAMES = Pattern.compile("campfire|flames|firestarter|_fire(_\\d+)?$");

    private static final Map<Player, Boolean> CHOKING = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean lookedUp;
    private static Method densityAt;
    private static Method findCurio;

    /** Checked twice a second by {@link #update}. */
    public static boolean isChoking(Player player) {
        return CHOKING.getOrDefault(player, false);
    }

    public static void update(ServerPlayer player) {
        boolean choking = !player.isCreative() && !player.isSpectator() && !player.isUnderWater()
                && (Config.SMOKE_BLOCKS_BREATHING.get() && ModList.get().isLoaded(BASE) && inSmoke(player) || CaveGas.surrounds(player))
                && !hasMask(player);
        CHOKING.put(player, choking);
    }

    public static boolean inSmoke(ServerPlayer player) {
        lookUp();
        if (densityAt != null) {
            try {
                if ((double) densityAt.invoke(null, player.serverLevel(), player) >= CHOKING_DENSITY) return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.warn("Could not read smoke from Burnt Additions; estimating it instead", e);
                densityAt = null;
            }
        }
        return estimate(player) >= CHOKING_ESTIMATE;
    }

    private static boolean hasMask(ServerPlayer player) {
        lookUp();
        Predicate<ItemStack> isMask = stack -> stack.is(MASKS) || stack.is(FORGE_MASKS);
        if (isMask.test(player.getItemBySlot(EquipmentSlot.HEAD))) return true;
        if (findCurio == null) return false;
        try {
            return findCurio.invoke(null, player, isMask) instanceof ItemStack worn && !worn.isEmpty();
        } catch (ReflectiveOperationException | RuntimeException e) {
            findCurio = null;
            return false;
        }
    }

    /** Smoke rises, so burning blocks below head height count fully and higher ones hardly at all. */
    private static double estimate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double smoke = 0.0;
        for (int x = -4; x <= 4; x++) {
            for (int y = -6; y <= 1; y++) {
                for (int z = -4; z <= 4; z++) {
                    BlockState state = level.getBlockState(pos.setWithOffset(head, x, y, z));
                    if (!state.is(ON_FIRE) || isCleanFlame(state)) continue;
                    double near = Math.max(0.0, 1.0 - Math.sqrt(x * x + z * z) / 5.0);
                    smoke += near * (y > 0 ? 0.3 : 1.0);
                }
            }
        }
        // Trapped under a roof, the same fire fills the air much faster.
        return level.canSeeSky(head) ? smoke : smoke * 2.0;
    }

    /** Campfires and bare flames are in BURNT's burning tag, but only burning material smokes badly. */
    private static boolean isCleanFlame(BlockState state) {
        if (state.getBlock() instanceof CampfireBlock || state.getBlock() instanceof BaseFireBlock) return true;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id != null && CLEAN_FLAMES.matcher(id.getPath()).find();
    }

    private static void lookUp() {
        if (lookedUp) return;
        lookedUp = true;
        if (!ModList.get().isLoaded(ADDITIONS)) return;
        densityAt = method("util.ToxicSmokeManager", "densityAt", ServerLevel.class, ServerPlayer.class);
        if (ModList.get().isLoaded("curios")) {
            findCurio = method("compat.CuriosBreathingCompat", "findEquipped", ServerPlayer.class, Predicate.class);
        }
    }

    private static Method method(String type, String name, Class<?>... parameters) {
        try {
            Method method = Class.forName("net.pixelbank.burntadditions." + type).getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Burnt Additions has changed ({} not found); some smoke support is reduced", name);
            return null;
        }
    }

    private BurntSmoke() {}
}
