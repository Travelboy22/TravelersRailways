package dev.travelboy.travelersrailways.stock;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The slots of one block on a built car (a chest or barrel among several), shown on their own. */
public class CarStorageView implements Container {
    private final TrainCar car;
    private final int start, size;

    public CarStorageView(TrainCar car, int start, int size) {
        this.car = car;
        this.start = start;
        this.size = size;
    }

    @Override public int getContainerSize() { return size; }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < size; i++) if (!getItem(i).isEmpty()) return false;
        return true;
    }

    @Override public ItemStack getItem(int slot) { return car.getItem(start + slot); }
    @Override public ItemStack removeItem(int slot, int amount) { return car.removeItem(start + slot, amount); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return car.removeItemNoUpdate(start + slot); }
    @Override public void setItem(int slot, ItemStack stack) { car.setItem(start + slot, stack); }
    @Override public void setChanged() { car.setChanged(); }
    @Override public boolean stillValid(Player player) { return car.stillValid(player); }

    @Override
    public void clearContent() {
        for (int i = 0; i < size; i++) car.setItem(start + i, ItemStack.EMPTY);
    }
}
