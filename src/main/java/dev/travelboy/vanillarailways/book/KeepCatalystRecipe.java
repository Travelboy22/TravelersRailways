package dev.travelboy.vanillarailways.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
 * A shapeless crafting recipe that gives back one of its ingredients, the catalyst, like the milk buckets in a cake:
 * the result is crafted and the catalyst stays in the crafting grid. Used for The Railway Handbook (a book plus any
 * item tagged {@code vanillarailways:guide_catalysts}).
 * <pre>
 * { "type": "vanillarailways:crafting_shapeless_keep_catalyst",
 *   "ingredients": [ {"item": "minecraft:book"}, {"tag": "vanillarailways:guide_catalysts"} ],
 *   "catalyst": {"tag": "vanillarailways:guide_catalysts"},
 *   "result": {"id": "vanillarailways:railway_handbook"} }
 * </pre>
 */
public class KeepCatalystRecipe extends ShapelessRecipe {
    final String group;
    final CraftingBookCategory category;
    final ItemStack result;
    final NonNullList<Ingredient> ingredients;
    final Ingredient catalyst;

    public KeepCatalystRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients, Ingredient catalyst) {
        super(group, category, result, ingredients);
        this.group = group;
        this.category = category;
        this.result = result;
        this.ingredients = ingredients;
        this.catalyst = catalyst;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        for (int i = 0; i < input.size(); i++) {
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
        private static final MapCodec<KeepCatalystRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(r -> r.group),
            CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(r -> r.category),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result),
            Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").flatXmap(list -> {
                if (list.isEmpty()) return DataResult.error(() -> "No ingredients");
                if (list.size() > 9) return DataResult.error(() -> "Too many ingredients");
                return DataResult.success(NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)));
            }, DataResult::success).forGetter(r -> r.ingredients),
            Ingredient.CODEC_NONEMPTY.fieldOf("catalyst").forGetter(r -> r.catalyst)
        ).apply(i, KeepCatalystRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, KeepCatalystRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeUtf(r.group);
                buf.writeEnum(r.category);
                buf.writeVarInt(r.ingredients.size());
                for (Ingredient ing : r.ingredients) Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ing);
                ItemStack.STREAM_CODEC.encode(buf, r.result);
                Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.catalyst);
            },
            buf -> {
                String group = buf.readUtf();
                CraftingBookCategory category = buf.readEnum(CraftingBookCategory.class);
                int n = buf.readVarInt();
                NonNullList<Ingredient> ings = NonNullList.withSize(n, Ingredient.EMPTY);
                for (int k = 0; k < n; k++) ings.set(k, Ingredient.CONTENTS_STREAM_CODEC.decode(buf));
                ItemStack result = ItemStack.STREAM_CODEC.decode(buf);
                Ingredient catalyst = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
                return new KeepCatalystRecipe(group, category, result, ings, catalyst);
            });

        @Override
        public MapCodec<KeepCatalystRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, KeepCatalystRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
