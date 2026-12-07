package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Frames are about to become a built train: {@code event.cancel()} stops it. */
public class TrainAssemblingKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final BlockPos controls;
    @Nullable private final Player player;
    private final int cars;

    public TrainAssemblingKubeEvent(ServerLevel level, BlockPos controls, @Nullable Player player, int cars) {
        this.level = level;
        this.controls = controls;
        this.player = player;
        this.cars = cars;
    }

    @Override public Level getLevel() { return level; }
    /** Where the Train Controls are. */
    public BlockPos getControls() { return controls; }
    /** The player who right-clicked the controls (null if a machine or command did it). */
    @Nullable public Player getPlayer() { return player; }
    /** How many cars the train will have. */
    public int getCars() { return cars; }
}
