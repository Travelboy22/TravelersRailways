package dev.travelboy.travelersrailways.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.travelboy.travelersrailways.block.SignWood;
import dev.travelboy.travelersrailways.init.ModRecipes;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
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
 * A shapeless recipe for a sign item whose result is made of the wood found among the ingredients: the planks, the
 * wooden sign or the sign item that went in. Same JSON as a vanilla shapeless recipe, with type
 * {@code travelersrailways:crafting_wood_sign}.
 */
public class WoodSignRecipe extends ShapelessRecipe {
    final String group;
    final CraftingBookCategory category;
    final ItemStack result;
    final NonNullList<Ingredient> ingredients;

    public WoodSignRecipe(ResourceLocation id, String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(id, group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        ItemStack out = result.copy();
        for (int i = 0; i < input.getContainerSize(); i++) {
            SignWood w = SignWood.of(input.getItem(i));
            if (w != null) return RailSignItem.withWood(out, w);
        }
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.WOOD_SIGN.get();
    }

    public static class Serializer implements RecipeSerializer<WoodSignRecipe> {
        @Override
        public WoodSignRecipe fromJson(ResourceLocation id, JsonObject json) {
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
            return new WoodSignRecipe(id, group, category, result, ings);
        }

        @Override
        public WoodSignRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            String group = buf.readUtf();
            CraftingBookCategory category = buf.readEnum(CraftingBookCategory.class);
            int n = buf.readVarInt();
            NonNullList<Ingredient> ings = NonNullList.withSize(n, Ingredient.EMPTY);
            for (int k = 0; k < n; k++) ings.set(k, Ingredient.fromNetwork(buf));
            return new WoodSignRecipe(id, group, category, buf.readItem(), ings);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, WoodSignRecipe r) {
            buf.writeUtf(r.group);
            buf.writeEnum(r.category);
            buf.writeVarInt(r.ingredients.size());
            for (Ingredient ing : r.ingredients) ing.toNetwork(buf);
            buf.writeItem(r.result);
        }
    }
}
