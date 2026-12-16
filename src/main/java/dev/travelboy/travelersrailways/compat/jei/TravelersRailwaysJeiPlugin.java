package dev.travelboy.travelersrailways.compat.jei;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples;
import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples.Example;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI support, loaded only by JEI (through {@link JeiPlugin}): the two special crafting recipes as worked examples in
 * the crafting category, and an info page for each. When EMI is also installed it shows our own EMI plugin, so this one
 * registers nothing (EMI would otherwise import it a second time through JEMI).
 */
@JeiPlugin
public class TravelersRailwaysJeiPlugin implements IModPlugin {
    private static boolean active() {
        return !ModList.get().isLoaded("emi");
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "jei_plugin");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!active()) return;
        List<Example> all = new ArrayList<>(SpecialCraftingExamples.signRewood());
        all.addAll(SpecialCraftingExamples.stockRestyle());
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        for (Example e : all) {
            NonNullList<Ingredient> slots = NonNullList.create();
            for (List<ItemStack> alternatives : e.slots()) slots.add(Ingredient.of(alternatives.toArray(ItemStack[]::new)));
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(e.id().getNamespace(), e.id().getPath().substring(1));
            recipes.add(new RecipeHolder<>(id, new ShapelessRecipe("", CraftingBookCategory.MISC, e.result(), slots)));
        }
        registration.addRecipes(RecipeTypes.CRAFTING, recipes);
        registration.addIngredientInfo(SpecialCraftingExamples.signs(), VanillaTypes.ITEM_STACK,
            SpecialCraftingExamples.signInfo().toArray(Component[]::new));
        registration.addIngredientInfo(SpecialCraftingExamples.restylable(), VanillaTypes.ITEM_STACK,
            SpecialCraftingExamples.restyleInfo().toArray(Component[]::new));
    }
}
