package dev.travelboy.travelersrailways.compat.viewer;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.block.SignWood;
import dev.travelboy.travelersrailways.init.ModItems;
import dev.travelboy.travelersrailways.init.ModTags;
import dev.travelboy.travelersrailways.item.RailSignItem;
import dev.travelboy.travelersrailways.stock.StockRegistry;
import dev.travelboy.travelersrailways.stock.StockStyle;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Worked examples of the two special crafting recipes, for recipe viewers (EMI, JEI), which can't list a
 * {@code CustomRecipe} by themselves: a sign, signal or junction sign with planks changes its wood, and a Steam
 * Locomotive or Passenger Coach with copper, dye, planks or shears changes its look. Each example is shapeless; every
 * slot lists the stacks that fit it.
 */
public final class SpecialCraftingExamples {
    private SpecialCraftingExamples() {}

    /** One shapeless example: the slots (each a list of alternatives), the result, and which slot stays in the grid (or -1). */
    public record Example(ResourceLocation id, List<List<ItemStack>> slots, ItemStack result, int keptSlot) {}

    private static final List<DeferredItem<RailSignItem>> SIGNS = List.of(ModItems.STATION_SIGN, ModItems.SIGNAL_SIGN,
        ModItems.PATH_SIGNAL, ModItems.ONEWAY_PATH_SIGNAL, ModItems.ENTRY_SIGNAL, ModItems.EXIT_SIGNAL, ModItems.COMBO_SIGNAL,
        ModItems.JUNCTION_SIGN);

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "/" + path);
    }

    private static Item planks(SignWood wood) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(wood.getSerializedName() + "_planks"));
    }

    private static List<ItemStack> tag(TagKey<Item> tag) {
        List<ItemStack> out = new ArrayList<>();
        BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> {
            for (Holder<Item> h : set) out.add(new ItemStack(h));
        });
        return out;
    }

    /** Every sign in every wood: the sign in any other wood plus that wood's planks. */
    public static List<Example> signRewood() {
        List<Example> out = new ArrayList<>();
        for (DeferredItem<RailSignItem> sign : SIGNS) {
            for (SignWood wood : SignWood.values()) {
                Item plank = planks(wood);
                if (plank == Items.AIR) continue;
                List<ItemStack> from = new ArrayList<>();
                for (SignWood other : SignWood.values()) if (other != wood) from.add(RailSignItem.withWood(new ItemStack(sign.get()), other));
                out.add(new Example(id("sign_rewood/" + sign.getId().getPath() + "/" + wood.getSerializedName()),
                    List.of(from, List.of(new ItemStack(plank))), RailSignItem.withWood(new ItemStack(sign.get()), wood), -1));
            }
        }
        return out;
    }

    private static ItemStack styled(Item item, int style) {
        return StockStyle.set(new ItemStack(item), style);
    }

    /** Each boiler copper for the Steam Locomotive; each cushion dye, wood and the shears for the Passenger Coach. */
    public static List<Example> stockRestyle() {
        List<Example> out = new ArrayList<>();
        Item loco = StockRegistry.STEAM_LOCOMOTIVE.get(), coach = StockRegistry.PASSENGER_COACH.get();
        for (int st = 0; st < ModTags.BOILER_COPPER.size(); st++) {
            List<ItemStack> copper = tag(ModTags.BOILER_COPPER.get(st));
            if (copper.isEmpty()) continue;
            int from = StockStyle.withCopper(0, st == 0 ? 3 : 0);
            out.add(new Example(id("stock_restyle/boiler/" + (st == 0 ? "copper" : StockStyle.STAGES[st] + "_copper")),
                List.of(List.of(styled(loco, from)), copper), styled(loco, StockStyle.withCopper(0, st)), -1));
        }
        for (DyeColor color : DyeColor.values()) {
            int cushion = color == DyeColor.RED ? 0 : color.getId() + 1;
            int from = color == DyeColor.RED ? StockStyle.withCushion(0, DyeColor.BLUE.getId() + 1) : 0;
            out.add(new Example(id("stock_restyle/cushions/" + color.getSerializedName()),
                List.of(List.of(styled(coach, from)), List.of(new ItemStack(DyeItem.byColor(color)))),
                styled(coach, StockStyle.withCushion(0, cushion)), -1));
        }
        List<ItemStack> removers = tag(ModTags.CUSHION_REMOVERS);
        if (!removers.isEmpty()) {
            out.add(new Example(id("stock_restyle/cushions/none"), List.of(List.of(styled(coach, 0)), removers),
                styled(coach, StockStyle.withCushion(0, StockStyle.NO_CUSHIONS)), 1));
        }
        for (SignWood wood : SignWood.values()) {
            Item plank = planks(wood);
            if (plank == Items.AIR) continue;
            out.add(new Example(id("stock_restyle/wood/" + wood.getSerializedName()),
                List.of(List.of(styled(coach, 0)), List.of(new ItemStack(plank))), styled(coach, StockStyle.withWood(0, wood.ordinal() + 1)), -1));
        }
        return out;
    }

    /** The items the sign info page is about. */
    public static List<ItemStack> signs() {
        List<ItemStack> out = new ArrayList<>();
        for (DeferredItem<RailSignItem> sign : SIGNS) out.add(new ItemStack(sign.get()));
        return out;
    }

    /** The items the restyle info page is about. */
    public static List<ItemStack> restylable() {
        return List.of(new ItemStack(StockRegistry.STEAM_LOCOMOTIVE.get()), new ItemStack(StockRegistry.PASSENGER_COACH.get()));
    }

    public static List<Component> signInfo() {
        return List.of(Component.translatable("travelersrailways.viewer.sign_rewood"));
    }

    public static List<Component> restyleInfo() {
        return List.of(Component.translatable("travelersrailways.viewer.stock_restyle"));
    }
}
