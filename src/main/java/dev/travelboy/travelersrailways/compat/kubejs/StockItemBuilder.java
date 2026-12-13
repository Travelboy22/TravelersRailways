package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.travelboy.travelersrailways.stock.StockItem;
import dev.travelboy.travelersrailways.stock.StockKind;
import dev.travelboy.travelersrailways.stock.StockVariant;
import dev.travelboy.travelersrailways.stock.StockVariants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * KubeJS item type {@code travelersrailways:rolling_stock}: a modpack's own locomotive, tender, wagon or coach. It
 * works like the standard one it is based on, with its own item, name and look. In a startup script:
 * <pre>
 * StartupEvents.registry('item', event => {
 *   event.create('red_coach', 'travelersrailways:rolling_stock')
 *     .base('passenger_coach')                // steam_locomotive, coal_tender, cargo_wagon or passenger_coach
 *     .displayName('Red Coach')
 *     .model('kubejs:train/red_coach')        // assets/kubejs/models/train/red_coach.json
 *   event.create('express_engine', 'travelersrailways:rolling_stock')
 *     .base('steam_locomotive')
 *     .models('kubejs:train/express_front', 'kubejs:train/express_cab')
 *     .topSpeed(0.6).acceleration(0.006)
 * })
 * </pre>
 */
public class StockItemBuilder extends ItemBuilder {
    public final transient StockVariant variant;

    public StockItemBuilder(ResourceLocation id) {
        super(id);
        variant = new StockVariant(id, StockKind.PASSENGER_COACH);
        unstackable();
    }

    /** Which standard vehicle it works like: steam_locomotive, coal_tender, cargo_wagon or passenger_coach. */
    public StockItemBuilder base(String kind) {
        StockKind k = StockVariants.kind(kind);
        if (k == null) throw new IllegalArgumentException("Unknown base '" + kind + "': use steam_locomotive, coal_tender, cargo_wagon or passenger_coach");
        variant.kind = k;
        return this;
    }

    /** Body model of a one-car vehicle (tender, wagon, coach), or of a locomotive's front. */
    public StockItemBuilder model(String model) {
        variant.models.clear();
        variant.models.add(ResourceLocation.parse(model));
        return this;
    }

    /** Body models of each car, front first (a locomotive: front, then cab). "" keeps a car's standard body. */
    public StockItemBuilder models(String... models) {
        variant.models.clear();
        for (String m : models) variant.models.add(m == null || m.isEmpty() ? null : ResourceLocation.parse(m));
        return this;
    }

    /** Locomotive: top speed in blocks per tick (default: the config's rollingStock.topSpeed). */
    public StockItemBuilder topSpeed(double v) { variant.topSpeed = v; return this; }

    /** Locomotive: how fast it speeds up, in blocks per tick per tick (default: rollingStock.steamAcceleration). */
    public StockItemBuilder acceleration(double v) { variant.acceleration = v; return this; }

    /** Coach: draw the standard benches and cushions inside its body (default true). */
    public StockItemBuilder benches(boolean v) { variant.benches = v; return this; }

    /** Tooltip line shown with Shift held (default: the standard vehicle's). */
    public StockItemBuilder description(String text) { variant.description = text; return this; }

    @Override
    public Item createObject() {
        StockVariants.register(variant);
        return new StockItem(createItemProperties(), variant);
    }

    @Override
    protected void generateItemModels(KubeAssetGenerator gen) {
        // with no look of its own, the item looks like the standard vehicle it is based on
        if (parentModel == null && baseTexture == null && (textures == null || textures.isEmpty()) && modelGenerator == null)
            gen.itemModel(id, m -> m.parent(ResourceLocation.fromNamespaceAndPath("travelersrailways", "item/" + variant.kind.id)));
        else super.generateItemModels(gen);
    }
}
