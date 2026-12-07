package dev.travelboy.travelersrailways.item;

import dev.travelboy.travelersrailways.block.SignWood;
import dev.travelboy.travelersrailways.init.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Any station sign, signal or junction sign plus one plank gives the same sign made of that plank's wood. */
public class SignRewoodRecipe extends CustomRecipe {
    public SignRewoodRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private record Parts(ItemStack sign, SignWood wood) {}

    private static Parts find(CraftingContainer input) {
        ItemStack sign = ItemStack.EMPTY;
        SignWood wood = null;
        int planks = 0;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof RailSignItem) {
                if (!sign.isEmpty()) return null;
                sign = s;
            } else if (s.is(ItemTags.PLANKS) && SignWood.of(s) != null) {
                if (++planks > 1) return null;
                wood = SignWood.of(s);
            } else {
                return null;
            }
        }
        if (sign.isEmpty() || wood == null || RailSignItem.wood(sign) == wood) return null;
        return new Parts(sign, wood);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        Parts p = find(input);
        return p == null ? ItemStack.EMPTY : RailSignItem.withWood(p.sign().copyWithCount(1), p.wood());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SIGN_REWOOD.get();
    }
}
