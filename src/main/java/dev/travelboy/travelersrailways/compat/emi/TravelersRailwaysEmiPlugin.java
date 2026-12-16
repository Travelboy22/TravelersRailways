package dev.travelboy.travelersrailways.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples;
import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples.Example;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI support, loaded only by EMI (through {@link EmiEntrypoint}). EMI can't show the two special crafting recipes
 * (changing a sign's wood, restyling a locomotive or coach), so they are listed here as worked examples, with an info
 * page for each.
 */
@EmiEntrypoint
public class TravelersRailwaysEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        List<Example> all = new ArrayList<>(SpecialCraftingExamples.signRewood());
        all.addAll(SpecialCraftingExamples.stockRestyle());
        for (Example e : all) {
            List<EmiIngredient> slots = new ArrayList<>();
            for (int i = 0; i < e.slots().size(); i++) {
                boolean kept = i == e.keptSlot();
                List<EmiStack> stacks = new ArrayList<>();
                for (ItemStack s : e.slots().get(i)) {
                    EmiStack stack = EmiStack.of(s);
                    if (kept) stack.setRemainder(EmiStack.of(s));
                    stacks.add(stack);
                }
                slots.add(EmiIngredient.of(stacks));
            }
            registry.addRecipe(new EmiCraftingRecipe(slots, EmiStack.of(e.result()), e.id(), true));
        }
        registry.addRecipe(new EmiInfoRecipe(SpecialCraftingExamples.signs().stream().map(s -> (EmiIngredient) EmiStack.of(s)).toList(),
            SpecialCraftingExamples.signInfo(), ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "/info/sign_rewood")));
        registry.addRecipe(new EmiInfoRecipe(SpecialCraftingExamples.restylable().stream().map(s -> (EmiIngredient) EmiStack.of(s)).toList(),
            SpecialCraftingExamples.restyleInfo(), ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "/info/stock_restyle")));
    }
}
