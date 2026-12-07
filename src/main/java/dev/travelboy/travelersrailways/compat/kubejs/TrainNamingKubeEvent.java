package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A player names a train with a name tag: {@code event.setName(...)} changes the name, {@code event.cancel()} refuses it. */
public class TrainNamingKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final AbstractMinecart car;
    @Nullable private final Player player;
    private String name;

    public TrainNamingKubeEvent(ServerLevel level, AbstractMinecart car, String name, @Nullable Player player) {
        this.level = level;
        this.car = car;
        this.name = name;
        this.player = player;
    }

    @Override public Level getLevel() { return level; }
    /** The car the name tag was used on. */
    public AbstractMinecart getCar() { return car; }
    @Nullable public Player getPlayer() { return player; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }
}
