package dev.travelboy.vanillarailways.init;

import dev.travelboy.vanillarailways.VanillaRailways;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public final class ModTags {
    private ModTags() {}

    /** Minecart entity types that stations, signals and junction routing leave alone (they behave like plain rails). */
    public static final TagKey<EntityType<?>> IGNORED_CARTS = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "ignored_carts"));

    /** Items that give a Steam Locomotive's boiler each copper stage when crafted with it (plain, exposed, weathered, oxidized). */
    public static final java.util.List<TagKey<net.minecraft.world.item.Item>> BOILER_COPPER = java.util.List.of(
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "boiler/copper")),
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "boiler/exposed_copper")),
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "boiler/weathered_copper")),
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "boiler/oxidized_copper")));
    /** Tools that take the cushions off a Passenger Coach when crafted with it (they stay in the grid). */
    public static final TagKey<net.minecraft.world.item.Item> CUSHION_REMOVERS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "cushion_removers"));
}
