package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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
public record Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId, List<Integer> gaps,
                         @Nullable List<Vec3> ctrl, boolean freeMine, boolean freeTheirs) {

    public Connection {
        gaps = List.copyOf(gaps);
        if (ctrl != null) ctrl = List.copyOf(ctrl);
    }

    public Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId, List<Integer> gaps) {
        this(other, mine, theirs, typeId, gaps, null, false, false);
    }

    public Connection(BlockPos other, EndDir mine, EndDir theirs, ResourceLocation typeId) {
        this(other, mine, theirs, typeId, List.of());
    }

    public Connection(BlockPos other, EndDir mine, EndDir theirs, RailType type) {
        this(other, mine, theirs, type.id, List.of());
    }

    /**
     * A piece with an exact shape, {@code g} seen from this end. An end marked free is not the middle of its block
     * facing one of the 8 ways: it is the exact spot where a piece was cut short at a gap, so the track keeps the
     * shape it had, and a new piece can carry on from that spot.
     */
    public static Connection exact(BlockPos other, EndDir mine, EndDir theirs, RailType type, CurveGeometry g, boolean freeMine, boolean freeTheirs) {
        return new Connection(other, mine, theirs, type.id, List.of(), List.of(g.p0, g.p1, g.p2, g.p3), freeMine, freeTheirs);
    }

    public RailType type() {
        return RailTypes.getOrRail(typeId);
    }

    public CurveGeometry geometry(BlockPos self) {
        if (ctrl != null) return new CurveGeometry(ctrl.get(0), ctrl.get(1), ctrl.get(2), ctrl.get(3));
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
        return new Connection(other, mine, theirs, typeId, newGaps.stream().distinct().sorted().toList(), ctrl, freeMine, freeTheirs);
    }

    /** The same piece seen from the other end. */
    public Connection reversed(BlockPos self) {
        List<Vec3> back = ctrl == null ? null : List.of(ctrl.get(3), ctrl.get(2), ctrl.get(1), ctrl.get(0));
        return new Connection(self, theirs, mine, typeId, gaps, back, freeTheirs, freeMine);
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
        if (ctrl != null) {
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (Vec3 v : ctrl) { l.add(net.minecraft.nbt.DoubleTag.valueOf(v.x)); l.add(net.minecraft.nbt.DoubleTag.valueOf(v.y)); l.add(net.minecraft.nbt.DoubleTag.valueOf(v.z)); }
            t.put("ctrl", l);
            if (freeMine) t.putBoolean("freeMine", true);
            if (freeTheirs) t.putBoolean("freeTheirs", true);
        }
        return t;
    }

    public static Connection load(CompoundTag t) {
        EndDir m = EndDir.byName(t.getString("mine")), o = EndDir.byName(t.getString("theirs"));
        ResourceLocation type = t.contains("type") ? ResourceLocation.tryParse(t.getString("type"))
            : t.getBoolean("powered") ? RailTypes.POWERED_RAIL.id : RailTypes.RAIL.id; // saves from before rail types
        List<Integer> gaps = java.util.Arrays.stream(t.getIntArray("gaps")).boxed().toList();
        List<Vec3> ctrl = null;
        net.minecraft.nbt.ListTag l = t.getList("ctrl", net.minecraft.nbt.Tag.TAG_DOUBLE);
        if (l.size() == 12) {
            ctrl = new java.util.ArrayList<>();
            for (int i = 0; i < 12; i += 3) ctrl.add(new Vec3(l.getDouble(i), l.getDouble(i + 1), l.getDouble(i + 2)));
        }
        return new Connection(BlockPos.of(t.getLong("other")), m == null ? EndDir.N : m, o == null ? EndDir.S : o,
            type == null ? RailTypes.RAIL.id : type, gaps, ctrl, ctrl != null && t.getBoolean("freeMine"), ctrl != null && t.getBoolean("freeTheirs"));
    }
}
