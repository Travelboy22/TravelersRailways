package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.init.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The Railway Handbook's recipe: a book and a catalyst make the Patchouli handbook, and the catalyst stays in the grid. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class BookGameTests {
    private static TransientCraftingContainer grid(ItemStack... items) {
        AbstractContainerMenu menu = new DummyMenu();
        TransientCraftingContainer c = new TransientCraftingContainer(menu, 3, 3);
        for (int i = 0; i < items.length; i++) c.setItem(i, items[i]);
        return c;
    }

    @GameTest(template = "empty24")
    public static void handbookRecipeKeepsCatalyst(GameTestHelper h) {
        var level = h.getLevel();
        var found = level.getRecipeManager().byKey(new ResourceLocation("travelersrailways", "railway_handbook"));
        h.assertTrue(found.isPresent(), "handbook recipe missing");
        CraftingRecipe recipe = (CraftingRecipe) found.get();
        var input = grid(new ItemStack(ModItems.EXIT_SIGNAL.get(), 3), ItemStack.EMPTY, new ItemStack(Items.BOOK));
        h.assertTrue(recipe.matches(input, level), "book + exit signal should match");
        ItemStack out = recipe.assemble(input, level.registryAccess());
        ItemStack book = vazkii.patchouli.api.PatchouliAPI.get().getBookStack(new net.minecraft.resources.ResourceLocation("travelersrailways:railway_handbook"));
        h.assertTrue(!book.isEmpty() && ItemStack.isSameItemSameTags(out, book), "result should be the Patchouli handbook, got " + out);
        var remaining = recipe.getRemainingItems(input);
        h.assertTrue(remaining.get(0).is(ModItems.EXIT_SIGNAL.get()) && remaining.get(0).getCount() == 1, "one exit signal should stay: " + remaining.get(0));
        h.assertTrue(remaining.get(2).isEmpty(), "the book should be used up");
        h.assertFalse(recipe.matches(grid(new ItemStack(Items.BOOK), new ItemStack(Items.RAIL)), level), "a plain rail is not a catalyst");
        h.succeed();
    }

    /** A menu with no slots, for crafting containers in tests (a named class: see CarWorkstations on anonymous subclasses). */
    static final class DummyMenu extends AbstractContainerMenu {
        DummyMenu() { super(null, -1); }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player player) { return true; }
    }
}
