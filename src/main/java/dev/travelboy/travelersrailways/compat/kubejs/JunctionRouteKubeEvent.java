package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * KubeJS event {@code TravelersRailwaysEvents.junctionRoute}: a cart reached a junction rail. Shows the way the
 * mod chose and the exits on offer; {@code setExit(...)} sends the cart another way.
 */
public class JunctionRouteKubeEvent implements KubeLevelEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final AbstractMinecart cart;
    private final Direction enteredFrom;
    private final List<Direction> exits;
    @Nullable private final String target;
    @Nullable private Direction exit;

    public JunctionRouteKubeEvent(ServerLevel level, BlockPos pos, AbstractMinecart cart, Direction enteredFrom, List<Direction> exits,
                                  @Nullable Direction exit, @Nullable String target) {
        this.level = level;
        this.pos = pos;
        this.cart = cart;
        this.enteredFrom = enteredFrom;
        this.exits = exits;
        this.exit = exit;
        this.target = target;
    }

    @Override public Level getLevel() { return level; }
    public BlockPos getPos() { return pos; }
    public AbstractMinecart getCart() { return cart; }
    /** Side of the junction the cart came in from. */
    public Direction getEnteredFrom() { return enteredFrom; }
    /** Sides the cart can leave through. */
    public List<Direction> getExits() { return exits; }
    /** Station the train is heading to, or null for carts without a schedule. */
    @Nullable public String getTarget() { return target; }
    /** The exit chosen so far (shortest route, or the default way). */
    @Nullable public Direction getExit() { return exit; }

    public void setExit(Object side) {
        Direction d = side instanceof Direction dir ? dir : Direction.byName(String.valueOf(side).toLowerCase(java.util.Locale.ROOT));
        if (d != null && exits.contains(d)) exit = d;
    }
}
