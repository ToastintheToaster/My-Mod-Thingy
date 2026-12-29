package com.injuryadaptation.prosthetic;

import com.google.gson.JsonObject;
import com.injuryadaptation.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A normal shaped recipe whose result remembers which planks were used. */
public class WoodenProstheticRecipe extends ShapedRecipe {
    public WoodenProstheticRecipe(ShapedRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(),
                base.getIngredients(), base.getResultItem(RegistryAccess.EMPTY), base.showNotification());
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ItemStack result = super.assemble(grid, access);
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack used = grid.getItem(i);
            if (used.is(ItemTags.PLANKS) && used.getItem() instanceof BlockItem planks) {
                ProstheticItem.setWood(result, planks.getBlock());
                break;
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Registry.WOODEN_PROSTHETIC_RECIPE.get();
    }

    public static class Serializer implements RecipeSerializer<WoodenProstheticRecipe> {
        @Override
        public WoodenProstheticRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new WoodenProstheticRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public WoodenProstheticRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new WoodenProstheticRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WoodenProstheticRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe);
        }
    }
}
