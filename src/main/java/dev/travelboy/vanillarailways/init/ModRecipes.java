package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.item.SignRewoodRecipe;
import dev.travelboy.vanillarailways.item.WoodSignRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Recipe types for signs made of different woods. */
public final class ModRecipes {
    private ModRecipes() {}

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, VanillaRailways.MODID);

    public static final RegistryObject<WoodSignRecipe.Serializer> WOOD_SIGN =
        SERIALIZERS.register("crafting_wood_sign", WoodSignRecipe.Serializer::new);
    public static final RegistryObject<SimpleCraftingRecipeSerializer<SignRewoodRecipe>> SIGN_REWOOD =
        SERIALIZERS.register("crafting_special_sign_rewood", () -> new SimpleCraftingRecipeSerializer<>(SignRewoodRecipe::new));
    public static final RegistryObject<SimpleCraftingRecipeSerializer<dev.travelboy.vanillarailways.stock.StockRestyleRecipe>> STOCK_RESTYLE =
        SERIALIZERS.register("crafting_special_stock_restyle", () -> new SimpleCraftingRecipeSerializer<>(dev.travelboy.vanillarailways.stock.StockRestyleRecipe::new));
}
