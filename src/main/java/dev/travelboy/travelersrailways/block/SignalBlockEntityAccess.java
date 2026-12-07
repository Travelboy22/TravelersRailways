package dev.travelboy.travelersrailways.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Read-only access to signal rules for tests, scripts and other mods. */
public final class SignalBlockEntityAccess {
    private SignalBlockEntityAccess() {}

    /** Would a block-family signal at {@code pos} let any train travelling {@code dir} through right now? */
    public static boolean blockClear(ServerLevel level, BlockPos pos, BlockState state, Direction dir) {
        return SignalBlockEntity.blockClear(level, pos, state, dir, null, 0);
    }
}
