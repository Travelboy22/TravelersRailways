package dev.travelboy.travelersrailways.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Railcraft Reborn's switch tracks (turnouts and wyes) as junctions: routing, signal sections and trains looking ahead
 * see all three of their ways, and a scheduled train is sent the right way by throwing the switch for it (its
 * {@code switched} property) just before it gets there. A switch with a Switch Lever, Motor or Router beside it is
 * left to that: Railcraft sets it. Nothing here needs Railcraft at compile time; the blocks are recognised by their
 * namespace and their {@code switched} property.
 */
public final class RailcraftSwitches {
    private RailcraftSwitches() {}

    @Nullable
    private static BooleanProperty switched(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof BooleanProperty b && p.getName().equals("switched")) return b;
        }
        return null;
    }

    /** True for a Railcraft switch track. */
    public static boolean is(BlockState state) {
        if (!(state.getBlock() instanceof BaseRailBlock)) return false;
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("railcraft")) return false;
        return switched(state) != null;
    }

    /** The two shapes the switch can take: not switched, switched. */
    private static RailShape[] shapes(BlockGetter level, BlockPos pos, BlockState state) {
        BooleanProperty sw = switched(state);
        BaseRailBlock rail = (BaseRailBlock) state.getBlock();
        return new RailShape[] {rail.getRailDirection(state.setValue(sw, false), level, pos, null),
            rail.getRailDirection(state.setValue(sw, true), level, pos, null)};
    }

    /** The side both shapes share (where the track splits from), or null. */
    @Nullable
    public static Direction trunk(BlockGetter level, BlockPos pos, BlockState state) {
        RailShape[] s = shapes(level, pos, state);
        for (RailGeometry.Exit e : RailGeometry.exits(s[0])) if (RailGeometry.hasSide(s[1], e.side())) return e.side();
        return null;
    }

    /** Every side a train can use. */
    public static List<Direction> sides(BlockGetter level, BlockPos pos, BlockState state) {
        List<Direction> out = new ArrayList<>(3);
        for (RailShape s : shapes(level, pos, state)) {
            for (RailGeometry.Exit e : RailGeometry.exits(s)) if (!out.contains(e.side())) out.add(e.side());
        }
        return out;
    }

    /** Ways out for a train arriving through {@code entered}: both legs from the trunk, the trunk from a leg. */
    public static List<Direction> exits(BlockGetter level, BlockPos pos, BlockState state, Direction entered) {
        Direction trunk = trunk(level, pos, state);
        List<Direction> out = new ArrayList<>(2);
        if (trunk == null) return out;
        if (entered == trunk) {
            for (Direction d : sides(level, pos, state)) if (d != trunk) out.add(d);
        } else if (sides(level, pos, state).contains(entered)) out.add(trunk);
        return out;
    }

    /** True if a Railcraft switch lever, motor or router stands beside it (then Railcraft sets the switch). */
    public static boolean hasActuator(Level level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Block b = level.getBlockState(pos.relative(d)).getBlock();
            var key = BuiltInRegistries.BLOCK.getKey(b);
            if (key.getNamespace().equals("railcraft") && key.getPath().startsWith("switch_track_")) return true;
        }
        return false;
    }

    /** The current way between {@code a} and {@code b} if one of the two shapes joins them, as the {@code switched} value. */
    @Nullable
    public static Boolean settingFor(BlockGetter level, BlockPos pos, BlockState state, Direction a, Direction b) {
        RailShape[] s = shapes(level, pos, state);
        for (int i = 0; i < 2; i++) if (RailGeometry.hasSide(s[i], a) && RailGeometry.hasSide(s[i], b)) return i == 1;
        return null;
    }

    /** The way out the switch leads a train arriving through {@code entered} as it is set now, or null. */
    @Nullable
    public static Direction currentExit(BlockGetter level, BlockPos pos, BlockState state, Direction entered) {
        RailShape now = ((BaseRailBlock) state.getBlock()).getRailDirection(state, level, pos, null);
        return RailGeometry.otherSide(now, entered);
    }

    private static Boolean loaded;

    private record Thrown(long pos, Direction exit, long tick) {}

    private static final java.util.Map<java.util.UUID, Thrown> THROWN = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Called every tick for a cart on rails: if it is about to run onto a Railcraft switch track (or is on one) and has
     * a schedule (or a driver), the switch is thrown its way. Coming from a leg, it is set for that leg.
     */
    public static void approach(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.vehicle.AbstractMinecart cart) {
        if (loaded == null) loaded = net.minecraftforge.fml.ModList.get().isLoaded("railcraft");
        if (!loaded || dev.travelboy.travelersrailways.train.Trains.ignored(cart)) return;
        Direction moving = RailGeometry.motionDirection(cart);
        if (moving == null) return;
        boolean driven = cart instanceof dev.travelboy.travelersrailways.stock.TrainCar car && car.train() != null && car.train().manual();
        if (!driven && dev.travelboy.travelersrailways.train.Trains.state(cart) == null) return;
        BlockPos here = cart.blockPosition();
        for (BlockPos p : new BlockPos[] {here, here.relative(moving), here.below(), here.below().relative(moving)}) {
            BlockState s = level.getBlockState(p);
            if (!is(s) || hasActuator(level, p)) continue;
            Direction entered = moving.getOpposite();
            if (!sides(level, p, s).contains(entered)) continue;
            List<Direction> exits = exits(level, p, s, entered);
            if (exits.isEmpty()) return;
            long now = level.getGameTime();
            Thrown t = THROWN.get(cart.getUUID());
            Direction exit;
            if (t != null && t.pos() == p.asLong() && now - t.tick() < 40 && exits.contains(t.exit())) exit = t.exit();
            else {
                exit = exits.size() == 1 ? exits.get(0)
                    : JunctionRouting.decide(level, p, cart, entered, exits, Nodes.powered(level, p));
                THROWN.put(cart.getUUID(), new Thrown(p.asLong(), exit, now));
                if (THROWN.size() > 512) THROWN.values().removeIf(x -> now - x.tick() > 100);
            }
            set(level, p, entered, exit);
            return;
        }
    }

    /** Throws the switch so the track joins {@code entered} and {@code exit} (if it isn't set so already). */
    public static void set(Level level, BlockPos pos, Direction entered, Direction exit) {
        BlockState state = level.getBlockState(pos);
        if (!is(state) || hasActuator(level, pos)) return;
        Boolean want = settingFor(level, pos, state, entered, exit);
        BooleanProperty sw = switched(state);
        if (want == null || state.getValue(sw) == want) return;
        level.setBlock(pos, state.setValue(sw, want), Block.UPDATE_ALL);
    }
}
