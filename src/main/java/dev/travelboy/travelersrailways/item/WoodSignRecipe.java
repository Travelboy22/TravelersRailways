package dev.travelboy.travelersrailways.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.travelboy.travelersrailways.block.SignWood;
import dev.travelboy.travelersrailways.init.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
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

    public WoodSignRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack out = result.copy();
        for (int i = 0; i < input.size(); i++) {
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
        private static final MapCodec<WoodSignRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(r -> r.group),
            CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(r -> r.category),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result),
            Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").flatXmap(list -> {
                if (list.isEmpty()) return DataResult.error(() -> "No ingredients");
                if (list.size() > 9) return DataResult.error(() -> "Too many ingredients");
                return DataResult.success(NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)));
            }, DataResult::success).forGetter(r -> r.ingredients)
        ).apply(i, WoodSignRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, WoodSignRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeUtf(r.group);
                buf.writeEnum(r.category);
                buf.writeVarInt(r.ingredients.size());
                for (Ingredient ing : r.ingredients) Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ing);
                ItemStack.STREAM_CODEC.encode(buf, r.result);
            },
            buf -> {
                String group = buf.readUtf();
                CraftingBookCategory category = buf.readEnum(CraftingBookCategory.class);
                int n = buf.readVarInt();
                NonNullList<Ingredient> ings = NonNullList.withSize(n, Ingredient.EMPTY);
                for (int k = 0; k < n; k++) ings.set(k, Ingredient.CONTENTS_STREAM_CODEC.decode(buf));
                return new WoodSignRecipe(group, category, ItemStack.STREAM_CODEC.decode(buf), ings);
            });

        @Override
        public MapCodec<WoodSignRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WoodSignRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
