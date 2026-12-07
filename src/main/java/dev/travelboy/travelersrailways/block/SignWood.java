package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The wood a station sign, signal or junction sign is made of. It decides the post and board textures of the sign
 * (and the colour of the item); it comes from the planks or sign used to craft it.
 */
public enum SignWood implements StringRepresentable {
    OAK(0xB8945F), SPRUCE(0x7A5A37), BIRCH(0xD2C17F), JUNGLE(0xA87452), ACACIA(0xB0603A), DARK_OAK(0x4E3319),
    MANGROVE(0x7F3B34), CHERRY(0xE6B9B2), BAMBOO(0xC9B456), CRIMSON(0x7A3757), WARPED(0x35837A);

    /** Signs made before woods existed, and signs crafted from wood no one knows, are spruce. */
    public static final SignWood DEFAULT = SPRUCE;
    public static final Codec<SignWood> CODEC = StringRepresentable.fromEnum(SignWood::values);
    public static final StreamCodec<ByteBuf, SignWood> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], SignWood::ordinal);

    /** Item tint for the wooden parts of the sign items. */
    public final int color;

    SignWood(int color) {
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "travelersrailways.wood." + getSerializedName();
    }

    /** The wood an item is made of: planks, logs, signs and so on by name, or a sign item's own wood. Null if none. */
    @Nullable
    public static SignWood of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof dev.travelboy.travelersrailways.item.RailSignItem) return dev.travelboy.travelersrailways.item.RailSignItem.wood(stack);
        // "oak_planks", "stripped_birch_log", and mod items that keep the wood in a folder such as "wood/planks/oak"
        SignWood best = null;
        for (String seg : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().split("/")) {
            if (seg.startsWith("stripped_")) seg = seg.substring("stripped_".length());
            for (SignWood w : values()) {
                String n = w.getSerializedName();
                if ((seg.equals(n) || seg.startsWith(n + "_")) && (best == null || n.length() > best.getSerializedName().length())) best = w;
            }
        }
        return best;
    }
}
