package dev.travelboy.travelersrailways.train;

import net.minecraft.world.Container;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

import java.util.List;

/** Looks at the item and fluid storage of a train's cars. */
public final class Cargo {
    private Cargo() {}

    /**
     * @param any   at least one car has storage
     * @param full  every slot and tank is full (true when there is no storage)
     * @param empty every slot and tank is empty (true when there is no storage)
     * @param fill  0..1 average fill level
     * @param hash  changes whenever the contents change
     */
    public record Stats(boolean any, boolean full, boolean empty, double fill, long hash) {}

    public static Stats stats(List<AbstractMinecart> cars) {
        boolean any = false, full = true, empty = true;
        double fillSum = 0;
        int fillCount = 0;
        long hash = 17;
        for (AbstractMinecart car : cars) {
            // locomotives and furnace carts: their inventories hold fuel, not cargo
            if (car instanceof dev.travelboy.travelersrailways.stock.TrainCar tc ? !tc.isCargo() : car.isPoweredCart()) continue;
            IItemHandler items = null;
            try {
                items = car.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
            } catch (Throwable ignored) {
            }
            if (items != null) {
                for (int i = 0; i < items.getSlots(); i++) {
                    ItemStack st = items.getStackInSlot(i);
                    int limit = Math.max(1, Math.min(items.getSlotLimit(i), st.isEmpty() ? 64 : st.getMaxStackSize()));
                    any = true;
                    if (st.getCount() < limit) full = false;
                    if (!st.isEmpty()) empty = false;
                    fillSum += Math.min(1.0, st.getCount() / (double) limit);
                    fillCount++;
                    hash = hash * 31 + (st.isEmpty() ? 0 : st.getItem().hashCode() * 7L + st.getCount());
                }
            } else if (car instanceof Container c) {
                for (int i = 0; i < c.getContainerSize(); i++) {
                    ItemStack st = c.getItem(i);
                    int limit = Math.max(1, Math.min(c.getMaxStackSize(), st.isEmpty() ? 64 : st.getMaxStackSize()));
                    any = true;
                    if (st.getCount() < limit) full = false;
                    if (!st.isEmpty()) empty = false;
                    fillSum += Math.min(1.0, st.getCount() / (double) limit);
                    fillCount++;
                    hash = hash * 31 + (st.isEmpty() ? 0 : st.getItem().hashCode() * 7L + st.getCount());
                }
            }
            IFluidHandler fluids = null;
            try {
                fluids = car.getCapability(ForgeCapabilities.FLUID_HANDLER).resolve().orElse(null);
            } catch (Throwable ignored) {
            }
            if (fluids != null) {
                for (int t = 0; t < fluids.getTanks(); t++) {
                    FluidStack fs = fluids.getFluidInTank(t);
                    int cap = Math.max(1, fluids.getTankCapacity(t));
                    any = true;
                    if (fs.getAmount() < cap) full = false;
                    if (!fs.isEmpty()) empty = false;
                    fillSum += Math.min(1.0, fs.getAmount() / (double) cap);
                    fillCount++;
                    hash = hash * 31 + (fs.isEmpty() ? 0 : fs.getFluid().hashCode() * 7L + fs.getAmount());
                }
            }
        }
        double fill = fillCount == 0 ? 0 : fillSum / fillCount;
        return new Stats(any, full, empty, fill, hash);
    }
}
