package dev.travelboy.travelersrailways.stock;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A modpack's own vehicle: one of the four ready-made kinds (locomotive, tender, wagon, coach), which it works like,
 * with its own item, name and look, and for a locomotive its own top speed and pull. Made by a KubeJS startup script
 * (item type {@code travelersrailways:rolling_stock}) or a JSON file in {@code config/travelersrailways/rolling_stock/}.
 * See {@link StockVariants}.
 */
public final class StockVariant {
    public final ResourceLocation id;
    public StockKind kind;
    /**
     * Body model of each car, front first (a locomotive has two cars: front and cab), as block-model ids such as
     * {@code kubejs:train/red_coach} (file {@code assets/kubejs/models/train/red_coach.json}). A missing one keeps the
     * standard body. Wheels, valve gear, the fire and coach benches are drawn as usual.
     */
    public final List<ResourceLocation> models = new ArrayList<>();
    /** Coach only: draw the standard benches and cushions inside (off for a model with its own seats). */
    public boolean benches = true;
    /** Locomotive only: its own top speed (blocks per tick) and how fast it speeds up, or null for the config's. */
    @Nullable public Double topSpeed, acceleration;
    /** Name shown on the item (when no translation is given for it), or null. */
    @Nullable public String name;
    /** Tooltip line shown with Shift held, or null for the standard kind's. */
    @Nullable public String description;
    @Nullable Item item;

    public StockVariant(ResourceLocation id, StockKind kind) {
        this.id = id;
        this.kind = kind;
    }

    /** The item of this vehicle (null for a variant made only by a test, with no item). */
    @Nullable
    public Item item() {
        return item;
    }

    /** The body model of car {@code index} (front first), or null for the standard one. */
    @Nullable
    public ResourceLocation model(int index) {
        return index >= 0 && index < models.size() ? models.get(index) : null;
    }
}
