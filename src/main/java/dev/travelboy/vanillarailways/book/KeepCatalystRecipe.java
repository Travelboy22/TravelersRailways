package dev.travelboy.vanillarailways.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * A shapeless crafting recipe that gives back one of its ingredients, the catalyst, like the milk buckets in a cake:
 * the result is crafted and the catalyst stays in the crafting grid. Used for The Railway Handbook (a book plus any
 * item tagged {@code vanillarailways:guide_catalysts}).
 */
public class KeepCatalystRecipe extends ShapelessRecipe {
    final String group;
    final CraftingBookCategory category;
    final ItemStack result;
    final NonNullList<Ingredient> ingredients;
    final Ingredient catalyst;

    public KeepCatalystRecipe(ResourceLocation id, String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients, Ingredient catalyst) {
        super(id, group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
        this.catalyst = catalyst;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && catalyst.test(stack)) {
                remaining.set(i, stack.copyWithCount(1));
                break;
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return BookRegistry.KEEP_CATALYST_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<KeepCatalystRecipe> {
        @Override
        public KeepCatalystRecipe fromJson(ResourceLocation id, JsonObject json) {
            String group = GsonHelper.getAsString(json, "group", "");
            CraftingBookCategory category = CraftingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC);
            JsonArray arr = GsonHelper.getAsJsonArray(json, "ingredients");
            NonNullList<Ingredient> ings = NonNullList.create();
            for (int i = 0; i < arr.size(); i++) {
                Ingredient ing = Ingredient.fromJson(arr.get(i), false);
                if (!ing.isEmpty()) ings.add(ing);
            }
            if (ings.isEmpty()) throw new JsonParseException("No ingredients");
            if (ings.size() > 9) throw new JsonParseException("Too many ingredients");
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            Ingredient catalyst = Ingredient.fromJson(json.get("catalyst"), false);
            return new KeepCatalystRecipe(id, group, category, result, ings, catalyst);
        }

        @Override
        public KeepCatalystRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            String group = buf.readUtf();
            CraftingBookCategory category = buf.readEnum(CraftingBookCategory.class);
            int n = buf.readVarInt();
            NonNullList<Ingredient> ings = NonNullList.withSize(n, Ingredient.EMPTY);
            for (int k = 0; k < n; k++) ings.set(k, Ingredient.fromNetwork(buf));
            ItemStack result = buf.readItem();
            Ingredient catalyst = Ingredient.fromNetwork(buf);
            return new KeepCatalystRecipe(id, group, category, result, ings, catalyst);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, KeepCatalystRecipe r) {
            buf.writeUtf(r.group);
            buf.writeEnum(r.category);
            buf.writeVarInt(r.ingredients.size());
            for (Ingredient ing : r.ingredients) ing.toNetwork(buf);
            buf.writeItem(r.result);
            r.catalyst.toNetwork(buf);
        }
    }
}
