package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * One curve piece as seen from one of its two end blocks: the other end's position, the direction the piece leaves
 * this end in, the direction it leaves the other end in, the kind of rail it was laid with, and which of its
 * sections have been broken out ({@code gaps}).
 * <p>
 * A piece is made of as many sections as the rails it cost ({@link Curves#segments}). Sections are numbered from the
 * owner end (the end with the smaller position, see {@link #ownedBy}), so both ends store the same numbers. A piece
 * with any gap is impassable: carts treat it as the end of the line and routing ignores it until it is mended.
 */
public record Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId, List<Integer> gaps) {

    public Connection {
        gaps = List.copyOf(gaps);
    }

    public Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId) {
        this(other, mine, theirs, typeId, List.of());
    }

    public Connection(BlockPos other, EndDir mine, EndDir theirs, RailType type) {
        this(other, mine, theirs, type.id, List.of());
    }

    public RailType type() {
        return RailTypes.getOrRail(typeId);
    }

    public CurveGeometry geometry(BlockPos self) {
        return CurveGeometry.of(self, mine, other, theirs);
    }

    /** True if no section is broken out, so carts can run along it. */
    public boolean intact() {
        return gaps.isEmpty();
    }

    public boolean hasGap(int section) {
        return gaps.contains(section);
    }

    /** The same piece with a different set of broken-out sections. */
    public Connection withGaps(List<Integer> newGaps) {
        return new Connection(other, mine, theirs, typeId, newGaps.stream().distinct().sorted().toList());
    }

    /** The same piece seen from the other end. */
    public Connection reversed(BlockPos self) {
        return new Connection(self, theirs, mine, typeId, gaps);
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
        if (!gaps.isEmpty()) t.putIntArray("gaps", gaps.stream().mapToInt(Integer::intValue).toArray());
        return t;
    }

    public static Connection load(CompoundTag t) {
        EndDir m = EndDir.byName(t.getString("mine")), o = EndDir.byName(t.getString("theirs"));
        ResourceLocation type = t.contains("type") ? ResourceLocation.tryParse(t.getString("type"))
            : t.getBoolean("powered") ? RailTypes.POWERED_RAIL.id : RailTypes.RAIL.id; // saves from before rail types
        List<Integer> gaps = java.util.Arrays.stream(t.getIntArray("gaps")).boxed().toList();
        return new Connection(BlockPos.of(t.getLong("other")), m == null ? EndDir.N : m, o == null ? EndDir.S : o,
            type == null ? RailTypes.RAIL.id : type, gaps);
    }
}
