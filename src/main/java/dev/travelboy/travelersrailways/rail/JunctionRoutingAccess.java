package dev.travelboy.travelersrailways.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;

/** Access to junction route choice for tests, scripts and other mods. */
public final class JunctionRoutingAccess {
    private JunctionRoutingAccess() {}

    public static Direction choose(ServerLevel level, RailNetwork net, BlockPos junction, Direction enteredFrom, String target, List<Direction> exits, UUID train) {
        return JunctionRouting.chooseByCost(level, net, junction, enteredFrom, target, exits, train);
    }
}
