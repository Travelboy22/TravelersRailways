package dev.travelboy.vanillarailways.curve;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * One curve piece as seen from one of its two end blocks: the other end's position, the direction the piece leaves
 * this end in, the direction it leaves the other end in, and whether it was laid with powered rails.
 */
public record Connection(BlockPos other, EndDir mine, EndDir theirs, boolean powered) {

    public CurveGeometry geometry(BlockPos self) {
        return CurveGeometry.of(self, mine, other, theirs);
    }

    /** The same piece seen from the other end. */
    public Connection reversed(BlockPos self) {
        return new Connection(self, theirs, mine, powered);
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
        if (powered) t.putBoolean("powered", true);
        return t;
    }

    public static Connection load(CompoundTag t) {
        EndDir m = EndDir.byName(t.getString("mine")), o = EndDir.byName(t.getString("theirs"));
        return new Connection(BlockPos.of(t.getLong("other")), m == null ? EndDir.N : m, o == null ? EndDir.S : o, t.getBoolean("powered"));
    }
}
