package dev.travelboy.travelersrailways.block;

import dev.travelboy.travelersrailways.rail.RailGeometry;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Rotation and mirroring of vanilla rail shapes for the mod's rail blocks, so structures and
 * {@code /place} turn junction, station and signal rails the same way vanilla turns its rails.
 */
final class RailShapes {
    private RailShapes() {}

    static RailShape rotate(RailShape s, Rotation r) {
        return switch (r) {
            case NONE -> s;
            case CLOCKWISE_90 -> RailGeometry.rotate(s, 1);
            case CLOCKWISE_180 -> RailGeometry.rotate(s, 2);
            case COUNTERCLOCKWISE_90 -> RailGeometry.rotate(s, 3);
        };
    }

    static RailShape mirror(RailShape s, Mirror m) {
        if (m == Mirror.NONE) return s;
        boolean lr = m == Mirror.LEFT_RIGHT; // flips north/south
        return switch (s) {
            case ASCENDING_NORTH -> lr ? RailShape.ASCENDING_SOUTH : s;
            case ASCENDING_SOUTH -> lr ? RailShape.ASCENDING_NORTH : s;
            case ASCENDING_EAST -> lr ? s : RailShape.ASCENDING_WEST;
            case ASCENDING_WEST -> lr ? s : RailShape.ASCENDING_EAST;
            case SOUTH_EAST -> lr ? RailShape.NORTH_EAST : RailShape.SOUTH_WEST;
            case SOUTH_WEST -> lr ? RailShape.NORTH_WEST : RailShape.SOUTH_EAST;
            case NORTH_WEST -> lr ? RailShape.SOUTH_WEST : RailShape.NORTH_EAST;
            case NORTH_EAST -> lr ? RailShape.SOUTH_EAST : RailShape.NORTH_WEST;
            default -> s;
        };
    }
}
