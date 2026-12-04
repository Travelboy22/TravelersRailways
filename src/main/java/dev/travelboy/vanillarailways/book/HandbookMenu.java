package dev.travelboy.vanillarailways.book;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import org.cyclops.cyclopscore.inventory.container.InventoryContainer;

/** The (empty) menu behind the open handbook. */
public class HandbookMenu extends InventoryContainer {
    public HandbookMenu(int id, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(id, playerInventory);
    }

    public HandbookMenu(int id, Inventory playerInventory) {
        super(BookRegistry.HANDBOOK_MENU.get(), id, playerInventory, new SimpleContainer(0));
    }

    @Override
    protected int getSizeInventory() {
        return 0;
    }
}
