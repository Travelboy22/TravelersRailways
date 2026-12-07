package dev.travelboy.travelersrailways.init;

import dev.travelboy.travelersrailways.TravelersRailways;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Item data components: schedules, sign wood, a curve being placed, vehicle styles and train frame contents.
 */
public final class ModDataComponents {
    private ModDataComponents() {}

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, TravelersRailways.MODID);

    /** The schedule written on a Schedule item (same NBT layout as on a cart). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> SCHEDULE = COMPONENTS.registerComponentType("schedule",
        b -> b.persistent(CompoundTag.CODEC).networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** The wood a station sign, signal or junction sign is made of (absent: the default, spruce). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.travelboy.travelersrailways.block.SignWood>> SIGN_WOOD =
        COMPONENTS.registerComponentType("sign_wood", b -> b.persistent(dev.travelboy.travelersrailways.block.SignWood.CODEC)
            .networkSynchronized(dev.travelboy.travelersrailways.block.SignWood.STREAM_CODEC));

    /** Start of a curve being placed with rails in hand: {pos, dir}. Removed once the curve is built or cancelled. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> CURVE_START = COMPONENTS.registerComponentType("curve_start",
        b -> b.persistent(CompoundTag.CODEC).networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    /** How a ready-made vehicle looks (see StockStyle); absent: the standard look. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STOCK_STYLE = COMPONENTS.registerComponentType("stock_style",
        b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
}
