package dev.travelboy.travelersrailways.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A train being held on a station or signal rail: which car is centred on the rail and which way it was going. */
public final class Holding {
    public final UUID train;
    public final UUID anchor;
    public final Direction direction;
    public int waited;

    public Holding(UUID train, UUID anchor, Direction direction) {
        this.train = train;
        this.anchor = anchor;
        this.direction = direction;
    }

    @Nullable
    public AbstractMinecart anchor(ServerLevel level) {
        Entity e = level.getEntity(anchor);
        return e instanceof AbstractMinecart c && !c.isRemoved() ? c : null;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("train", train);
        tag.putUUID("anchor", anchor);
        tag.putString("dir", direction.getSerializedName());
        tag.putInt("waited", waited);
        return tag;
    }

    @Nullable
    public static Holding load(CompoundTag tag) {
        if (!tag.hasUUID("train") || !tag.hasUUID("anchor")) return null;
        Direction d = Direction.byName(tag.getString("dir"));
        Holding h = new Holding(tag.getUUID("train"), tag.getUUID("anchor"), d == null ? Direction.NORTH : d);
        h.waited = tag.getInt("waited");
        return h;
    }

    /** Direction a cart travels along a straight rail, from its velocity or else from the rail's axis. */
    public static Direction travelDirection(AbstractMinecart cart, BlockPos pos, Direction.Axis axis) {
        Direction d = dev.travelboy.travelersrailways.rail.RailGeometry.motionDirection(cart);
        if (d != null && d.getAxis() == axis) return d;
        double off = axis == Direction.Axis.X ? cart.getX() - (pos.getX() + 0.5) : cart.getZ() - (pos.getZ() + 0.5);
        // a cart still before the centre is heading towards it
        return axis == Direction.Axis.X ? (off <= 0 ? Direction.EAST : Direction.WEST) : (off <= 0 ? Direction.SOUTH : Direction.NORTH);
    }
}
