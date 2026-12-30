package com.injuryadaptation.temperature;

import com.injuryadaptation.InjuryAdaptation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Finds armor made with leather, wool and similar, from any mod: by tag, by name, by what repairs
 * it, and by its recipe, including materials that were themselves made from something warm.
 */
public final class Insulation {
    /** Prototype: Pain counts 17 points across all four pieces as its best insulation. */
    private static final float BASE = 2.5F;
    private static final float FULL = 4.25F;
    private static final int RECIPE_DEPTH = 2;

    private static final List<TagKey<Item>> WARM_TAGS = List.of(ItemTags.WOOL, ItemTags.WOOL_CARPETS,
            tag(InjuryAdaptation.MOD_ID, "insulating"), tag("forge", "leather"), tag("forge", "wool"),
            tag("forge", "fabrics"), tag("forge", "cloth"), tag("forge", "fur"));
    private static final Set<String> WARM_WORDS = Set.of("leather", "hide", "wool", "woolen", "woollen", "fur", "furs",
            "pelt", "fleece", "sheepskin", "cloth", "fabric", "felt", "silk", "cotton", "linen", "canvas", "quilt",
            "quilted", "padded", "gambeson", "knit", "knitted", "netherweave");

    private static Map<Item, List<Recipe<?>>> recipesByResult;

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, new ResourceLocation(namespace, path));
    }

    /** Called when recipes or tags reload. */
    public static synchronized void clear() {
        recipesByResult = null;
    }

    /** Prototype: Pain's own value for this armor, raised if it is made of something warm. */
    public static synchronized float improve(Item item, Level level, float original) {
        float share = isWarm(item) ? 1.0F : 0.0F;
        if (share < 1.0F && item instanceof ArmorItem armor) share = Math.max(share, repairShare(armor));
        if (share < 1.0F && level != null) share = Math.max(share, recipeShare(item, level, RECIPE_DEPTH));
        return share <= 0.0F ? original : Math.max(original, BASE + (FULL - BASE) * share);
    }

    private static boolean isWarm(Item item) {
        ItemStack stack = new ItemStack(item);
        for (TagKey<Item> tag : WARM_TAGS) {
            if (stack.is(tag)) return true;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        if (id == null) return false;
        for (String word : id.getPath().split("[_/]")) {
            if (WARM_WORDS.contains(word)) return true;
        }
        return false;
    }

    private static float repairShare(ArmorItem armor) {
        try {
            for (ItemStack stack : armor.getMaterial().getRepairIngredient().getItems()) {
                if (isWarm(stack.getItem())) return 0.75F;
            }
        } catch (RuntimeException ignored) {
            // Some mods' materials have no usable repair item.
        }
        return 0.0F;
    }

    /** How much of the best matching recipe is warm material, 0 to 1. */
    private static float recipeShare(Item item, Level level, int depth) {
        float best = 0.0F;
        for (Recipe<?> recipe : recipes(level).getOrDefault(item, List.of())) {
            float warm = 0.0F;
            int count = 0;
            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] options = ingredient.getItems();
                if (options.length == 0) continue;
                count++;
                Item option = options[0].getItem();
                if (option == item) continue;
                if (isWarm(option)) warm += 1.0F;
                else if (depth > 1) warm += recipeShare(option, level, depth - 1);
            }
            if (count > 0) best = Math.max(best, warm / count);
        }
        return best;
    }

    private static Map<Item, List<Recipe<?>>> recipes(Level level) {
        if (recipesByResult == null) {
            recipesByResult = new HashMap<>();
            for (Recipe<?> recipe : level.getRecipeManager().getRecipes()) {
                try {
                    ItemStack result = recipe.getResultItem(level.registryAccess());
                    if (result != null && !result.isEmpty()) {
                        recipesByResult.computeIfAbsent(result.getItem(), i -> new ArrayList<>()).add(recipe);
                    }
                } catch (RuntimeException ignored) {
                    // A broken recipe in another mod shouldn't stop the rest.
                }
            }
        }
        return recipesByResult;
    }

    private Insulation() {}
}
