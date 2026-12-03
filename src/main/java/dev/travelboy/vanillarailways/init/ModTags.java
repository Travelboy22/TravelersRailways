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
}
