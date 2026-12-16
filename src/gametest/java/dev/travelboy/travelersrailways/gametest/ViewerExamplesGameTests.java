package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples;
import dev.travelboy.travelersrailways.compat.viewer.SpecialCraftingExamples.Example;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The worked examples shown in EMI and JEI are real: every combination of their slots crafts exactly the shown result. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class ViewerExamplesGameTests {
    @GameTest(template = "empty24")
    public static void viewerExamplesCraft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<Example> all = new ArrayList<>(SpecialCraftingExamples.signRewood());
        int signs = all.size();
        all.addAll(SpecialCraftingExamples.stockRestyle());
        h.assertTrue(signs == 8 * 11, "expected 88 sign examples, got " + signs);
        h.assertTrue(all.size() - signs == 4 + 16 + 1 + 11, "expected 32 restyle examples, got " + (all.size() - signs));
        int checked = 0;
        for (Example e : all) {
            for (ItemStack a : e.slots().get(0)) {
                for (ItemStack b : e.slots().get(1)) {
                    // both orders: the recipes are shapeless
                    for (boolean swap : new boolean[] {false, true}) {
                        List<ItemStack> grid = swap ? List.of(b.copy(), a.copy()) : List.of(a.copy(), b.copy());
                        CraftingInput input = CraftingInput.of(2, 1, grid);
                        Optional<RecipeHolder<CraftingRecipe>> r = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
                        h.assertTrue(r.isPresent(), e.id() + ": " + a + " + " + b + " crafts nothing");
                        ItemStack out = r.get().value().assemble(input, level.registryAccess());
                        h.assertTrue(ItemStack.isSameItemSameComponents(out, e.result()) && out.getCount() == e.result().getCount(),
                            e.id() + ": " + a + " + " + b + " gave " + out + " " + out.getComponentsPatch() + ", shown " + e.result() + " " + e.result().getComponentsPatch());
                        NonNullList<ItemStack> left = r.get().value().getRemainingItems(input);
                        int keptAt = e.keptSlot() < 0 ? -1 : (swap ? 1 - e.keptSlot() : e.keptSlot());
                        for (int i = 0; i < 2; i++) {
                            h.assertTrue(left.get(i).isEmpty() != (i == keptAt), e.id() + ": slot " + i + " leaves " + left.get(i));
                        }
                        checked++;
                    }
                }
            }
        }
        h.assertTrue(checked > 0, "nothing checked");
        h.succeed();
    }
}
