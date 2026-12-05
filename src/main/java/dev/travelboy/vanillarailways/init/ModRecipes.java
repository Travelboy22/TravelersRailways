package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.item.SignRewoodRecipe;
import dev.travelboy.vanillarailways.item.WoodSignRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Recipe types for signs made of different woods. */
public final class ModRecipes {
    private ModRecipes() {}

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, VanillaRailways.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, WoodSignRecipe.Serializer> WOOD_SIGN =
        SERIALIZERS.register("crafting_wood_sign", WoodSignRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<SignRewoodRecipe>> SIGN_REWOOD =
        SERIALIZERS.register("crafting_special_sign_rewood", () -> new SimpleCraftingRecipeSerializer<>(SignRewoodRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<dev.travelboy.vanillarailways.stock.StockRestyleRecipe>> STOCK_RESTYLE =
        SERIALIZERS.register("crafting_special_stock_restyle", () -> new SimpleCraftingRecipeSerializer<>(dev.travelboy.vanillarailways.stock.StockRestyleRecipe::new));
}
