package dev.travelboy.travelersrailways.curve;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The 8 directions a curve piece can leave its end block in: the 4 sides and the 4 diagonals. */
public enum EndDir implements StringRepresentable {
    N(0, -1), NE(1, -1), E(1, 0), SE(1, 1), S(0, 1), SW(-1, 1), W(-1, 0), NW(-1, -1);

    public final int dx, dz;

    EndDir(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public boolean diagonal() {
        return dx != 0 && dz != 0;
    }

    /** Unit vector (horizontal). */
    public Vec3 vec() {
        double len = Math.sqrt(dx * dx + dz * dz);
        return new Vec3(dx / len, 0, dz / len);
    }

    public EndDir opposite() {
        return values()[(ordinal() + 4) % 8];
    }

    @Nullable
    public Direction cardinal() {
        return switch (this) {
            case N -> Direction.NORTH;
            case E -> Direction.EAST;
            case S -> Direction.SOUTH;
            case W -> Direction.WEST;
            default -> null;
        };
    }

    public static EndDir of(Direction d) {
        return switch (d) {
            case NORTH -> N;
            case EAST -> E;
            case SOUTH -> S;
            default -> W;
        };
    }

    /** The one of the 8 directions closest to a horizontal yaw-style vector. */
    public static EndDir nearest(double x, double z) {
        double angle = Math.atan2(x, -z); // 0 = north, clockwise
        int i = (int) Math.round(angle / (Math.PI / 4));
        return values()[((i % 8) + 8) % 8];
    }

    @Nullable
    public static EndDir byName(String name) {
        for (EndDir d : values()) if (d.name().equalsIgnoreCase(name)) return d;
        return null;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
