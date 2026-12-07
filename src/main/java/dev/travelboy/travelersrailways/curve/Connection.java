package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * One curve piece as seen from one of its two end blocks: the other end's position, the direction the piece leaves
 * this end in, the direction it leaves the other end in, and the kind of rail it was laid with.
 */
public record Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId) {

    public Connection(BlockPos other, EndDir mine, EndDir theirs, RailType type) {
        this(other, mine, theirs, type.id);
    }

    public RailType type() {
        return RailTypes.getOrRail(typeId);
    }

    public CurveGeometry geometry(BlockPos self) {
        return CurveGeometry.of(self, mine, other, theirs);
    }

    /** The same piece seen from the other end. */
    public Connection reversed(BlockPos self) {
        return new Connection(self, theirs, mine, typeId);
    }

    /** Deterministic owner (draws it, drops its rails): the end with the smaller position. */
    public boolean ownedBy(BlockPos self) {
        return self.asLong() < other.asLong();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("other", other.asLong());
        t.putString("mine", mine.name());
        t.putString("theirs", theirs.name());
        t.putString("type", typeId.toString());
        return t;
    }

    public static Connection load(CompoundTag t) {
        EndDir m = EndDir.byName(t.getString("mine")), o = EndDir.byName(t.getString("theirs"));
        ResourceLocation type = t.contains("type") ? ResourceLocation.tryParse(t.getString("type"))
            : t.getBoolean("powered") ? RailTypes.POWERED_RAIL.id : RailTypes.RAIL.id; // saves from before rail types
        return new Connection(BlockPos.of(t.getLong("other")), m == null ? EndDir.N : m, o == null ? EndDir.S : o,
            type == null ? RailTypes.RAIL.id : type);
    }
}
