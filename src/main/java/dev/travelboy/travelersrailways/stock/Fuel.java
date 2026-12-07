package dev.travelboy.travelersrailways.stock;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

/** Furnace fuel for steam locomotives. */
public final class Fuel {
    private Fuel() {}

    public static int burnTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int t = LocomotiveFuels.burnTime(stack);
        if (t >= 0) return t;
        int furnace = net.minecraftforge.common.ForgeHooks.getBurnTime(stack, RecipeType.SMELTING);
        if (furnace > 0) return furnace;
        return t == -2 ? LocomotiveFuels.TAG_BURN_TIME : 0;
    }

    public static boolean isFuel(ItemStack stack) {
        return burnTime(stack) > 0;
    }

    /** Puts as much of the stack as fits into the car; returns what is left. */
    public static ItemStack insert(TrainCar car, ItemStack stack) {
        for (int i = 0; i < car.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack in = car.getItem(i);
            if (in.isEmpty()) {
                car.setItem(i, stack.copy());
                return ItemStack.EMPTY;
            }
            if (ItemStack.isSameItemSameTags(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                stack.shrink(move);
            }
        }
        return stack;
    }

    /** Takes one fuel item from the car: returns its burn time (0 if there was none). */
    public static int takeOne(TrainCar car) {
        for (int i = 0; i < car.getContainerSize(); i++) {
            ItemStack in = car.getItem(i);
            int t = burnTime(in);
            if (t <= 0) continue;
            ItemStack remainder = in.getCraftingRemainingItem();
            in.shrink(1);
            if (in.isEmpty() && !remainder.isEmpty()) car.setItem(i, remainder);
            return t;
        }
        return 0;
    }
}
