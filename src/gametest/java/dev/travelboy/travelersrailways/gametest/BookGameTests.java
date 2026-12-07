package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The Railway Handbook's recipe: a book and a catalyst make the Patchouli handbook, and the catalyst stays in the grid. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class BookGameTests {
    @GameTest(template = "empty24")
    public static void handbookRecipeKeepsCatalyst(GameTestHelper h) {
        var level = h.getLevel();
        var holder = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("travelersrailways", "railway_handbook"));
        h.assertTrue(holder.isPresent(), "handbook recipe missing");
        CraftingRecipe recipe = (CraftingRecipe) holder.get().value();
        CraftingInput input = CraftingInput.of(3, 1, List.of(new ItemStack(ModItems.EXIT_SIGNAL.get(), 3), ItemStack.EMPTY, new ItemStack(Items.BOOK)));
        h.assertTrue(recipe.matches(input, level), "book + exit signal should match");
        ItemStack out = recipe.assemble(input, level.registryAccess());
        ItemStack book = vazkii.patchouli.api.PatchouliAPI.get().getBookStack(net.minecraft.resources.ResourceLocation.parse("travelersrailways:railway_handbook"));
        h.assertTrue(!book.isEmpty() && ItemStack.isSameItemSameComponents(out, book), "result should be the Patchouli handbook, got " + out);
        var remaining = recipe.getRemainingItems(input);
        h.assertTrue(remaining.get(0).is(ModItems.EXIT_SIGNAL.get()) && remaining.get(0).getCount() == 1, "one exit signal should stay: " + remaining.get(0));
        h.assertTrue(remaining.get(2).isEmpty(), "the book should be used up");
        CraftingInput noCatalyst = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.RAIL)));
        h.assertFalse(recipe.matches(noCatalyst, level), "a plain rail is not a catalyst");
        h.succeed();
    }
}
