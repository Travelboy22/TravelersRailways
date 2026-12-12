package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveRiding;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Rails a train stands on can't be broken. Without the rail a built train would be left hanging in the air (it
 * can still be packed up into items, see {@link TrainAssembly#packUp}), so players are stopped before that happens:
 * the rail under any car of a Traveler's Railways train. Curve track can be broken under a train: the train breaks.
 */
public final class RailProtection {
    private RailProtection() {}

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getState().getBlock() instanceof BaseRailBlock)) return;
        // a curve's end block can go: trains on its curves break (see CurveRiding#wreckTrains)
        if (event.getState().getBlock() instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlock) return;
        BlockPos pos = event.getPos();
        if (trainOn(level, pos)) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("travelersrailways.rail.train_on_rail"), true);
        }
    }

    /** True if a car of a Traveler's Railways train stands on this rail, or anything rides a curve piece ending here. */
    public static boolean trainOn(ServerLevel level, BlockPos pos) {
        if (!level.getEntitiesOfClass(TrainCar.class, new AABB(pos).inflate(0.05, 0.6, 0.05), c -> !c.isRemoved()).isEmpty()) return true;
        if (level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            for (Connection c : be.connections()) {
                if (CurveRiding.occupant(CurveRiding.PieceKey.of(pos, c.other()), null, level) != null) return true;
            }
        }
        return false;
    }
}
