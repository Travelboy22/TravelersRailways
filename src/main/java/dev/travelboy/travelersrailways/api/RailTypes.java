package dev.travelboy.travelersrailways.api;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** All known {@link RailType}s, by id, block and item. */
public final class RailTypes {
    private RailTypes() {}

    private static final Map<ResourceLocation, RailType> BY_ID = new LinkedHashMap<>();

    public static final RailType RAIL = register(RailType.of("minecraft:rail"));
    /** Laid as curve pieces, powered rail pushes carts along like an always-on powered rail. */
    public static final RailType POWERED_RAIL = register(RailType.of("minecraft:powered_rail").acceleration(0.06).corners(false));

    /** Adds a type (or replaces one with the same id). Call during mod loading / KubeJS startup. */
    public static synchronized RailType register(RailType type) {
        type.freezeDefaults();
        BY_ID.put(type.id, type);
        return type;
    }

    @Nullable
    public static RailType get(ResourceLocation id) {
        return BY_ID.get(id);
    }

    /** The type with this id, or plain rail if there is none (old saves, removed scripts). */
    public static RailType getOrRail(@Nullable ResourceLocation id) {
        RailType t = id == null ? null : BY_ID.get(id);
        return t == null ? RAIL : t;
    }

    @Nullable
    public static RailType byBlock(Block block) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        for (RailType t : BY_ID.values()) if (t.blockId.equals(key)) return t;
        return null;
    }

    @Nullable
    public static RailType byState(BlockState state) {
        return byBlock(state.getBlock());
    }

    /** The type laid when curving with this item in hand (null if it isn't a rail, or can't be curved). */
    @Nullable
    public static RailType byItem(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Item item = stack.getItem();
        for (RailType t : BY_ID.values()) if (t.item() == item) return t;
        return null;
    }

    public static Collection<RailType> all() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }

    /** Undoes changes made by server scripts (called before they run again on /reload). */
    public static synchronized void restoreDefaults() {
        for (RailType t : BY_ID.values()) t.restoreDefaults();
    }
}
