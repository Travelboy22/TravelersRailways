package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.block.SignWood;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Changes how a ready-made vehicle looks: a Steam Locomotive with a copper block (plain, exposed, weathered or
 * oxidized) gets a boiler of that copper; a Passenger Coach with a dye gets cushions of that colour, with planks gets
 * panels of that wood, and with shears loses its cushions (the shears stay in the grid).
 */
public class StockRestyleRecipe extends CustomRecipe {
    public StockRestyleRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    /** The boiler copper stage this item gives (0 plain to 3 oxidized, from the travelersrailways:boiler/* tags), or -1. */
    private static int stage(ItemStack s) {
        for (int i = dev.travelboy.travelersrailways.init.ModTags.BOILER_COPPER.size() - 1; i >= 0; i--)
            if (s.is(dev.travelboy.travelersrailways.init.ModTags.BOILER_COPPER.get(i))) return i;
        return -1;
    }

    /** The restyled vehicle, or EMPTY if this grid isn't a restyle (or changes nothing). */
    private static ItemStack result(CraftingContainer input) {
        ItemStack vehicle = ItemStack.EMPTY, tool = ItemStack.EMPTY;
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof StockItem si && (si.kind == StockKind.STEAM_LOCOMOTIVE || si.kind == StockKind.PASSENGER_COACH)) {
                if (!vehicle.isEmpty()) return ItemStack.EMPTY;
                vehicle = s;
            } else {
                if (!tool.isEmpty()) return ItemStack.EMPTY;
                tool = s;
            }
        }
        if (vehicle.isEmpty() || tool.isEmpty()) return ItemStack.EMPTY;
        StockKind kind = ((StockItem) vehicle.getItem()).kind;
        int old = StockStyle.get(vehicle), style = old;
        if (kind == StockKind.STEAM_LOCOMOTIVE) {
            int st = stage(tool);
            if (st < 0) return ItemStack.EMPTY;
            style = StockStyle.withCopper(style, st);
        } else if (tool.getItem() instanceof DyeItem dye) {
            style = StockStyle.withCushion(style, dye.getDyeColor() == net.minecraft.world.item.DyeColor.RED ? 0 : dye.getDyeColor().getId() + 1);
        } else if (tool.is(dev.travelboy.travelersrailways.init.ModTags.CUSHION_REMOVERS)) {
            style = StockStyle.withCushion(style, StockStyle.NO_CUSHIONS);
        } else if (tool.is(ItemTags.PLANKS) && SignWood.of(tool) != null) {
            style = StockStyle.withWood(style, SignWood.of(tool).ordinal() + 1);
        } else return ItemStack.EMPTY;
        if (style == old) return ItemStack.EMPTY;
        ItemStack out = vehicle.copy();
        out.setCount(1);
        return StockStyle.set(out, style);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level) {
        return !result(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
        return result(input);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
        NonNullList<ItemStack> out = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < input.getContainerSize(); i++) {
            ItemStack s = input.getItem(i);
            if (s.is(dev.travelboy.travelersrailways.init.ModTags.CUSHION_REMOVERS)) {
                ItemStack keep = s.copy();
                keep.setCount(1);
                out.set(i, keep);
            }
            else if (s.hasCraftingRemainingItem()) out.set(i, s.getCraftingRemainingItem());
        }
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return dev.travelboy.travelersrailways.init.ModRecipes.STOCK_RESTYLE.get();
    }
}
