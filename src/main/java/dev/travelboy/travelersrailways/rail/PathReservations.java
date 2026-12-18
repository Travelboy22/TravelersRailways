package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.curve.CurveRiding;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * OpenTTD-style path reservations. A train at a path signal reserves the track it will use, block by block, up to
 * the next safe waiting point (the front of a signal, or the end of the line). Other trains may use the same
 * section on paths that do not share a block. Blocks are given back as soon as the last car of the train has left
 * them. While a path is reserved, the junctions on it are set for that train.
 */
public final class PathReservations {
    /** Longest path reserved in one go (blocks). Past this the train simply goes on to the next signal. */
    private static final int MAX_LENGTH = 512;
    /** A path a train never entered is given back after this many ticks. */
    private static final int UNUSED_TIMEOUT = 600;

    /** One element of a path: a rail block, or a curve piece. */
    private record Elem(long pos, @Nullable CurveRiding.PieceKey piece) {
        static Elem of(BlockPos p) {
            return new Elem(p.asLong(), null);
        }

        static Elem of(CurveRiding.PieceKey k) {
            return new Elem(Long.MIN_VALUE, k);
        }
    }

    private record Plan(BlockPos junction, Direction enteredFrom, Direction exit) {}

    private static final class TrainPath {
        final UUID train;
        UUID anchor;
        final List<Elem> elems = new ArrayList<>();
        boolean entered;
        long created;
        /** Cars of the train that have been on the path: blocks are only given back once every car has. */
        final Set<UUID> seen = new HashSet<>();

        TrainPath(UUID train, UUID anchor, long created) {
            this.train = train;
            this.anchor = anchor;
            this.created = created;
        }
    }

    private final RailNetwork net;
    private final Map<Long, UUID> tiles = new HashMap<>();
    private final Map<CurveRiding.PieceKey, UUID> pieces = new HashMap<>();
    private final Map<UUID, TrainPath> paths = new HashMap<>();

    PathReservations(RailNetwork net) {
        this.net = net;
    }

    @Nullable
    public UUID owner(BlockPos pos) {
        return tiles.get(pos.asLong());
    }

    public boolean hasPath(UUID train) {
        return paths.containsKey(train);
    }

    /** A train other than {@code except} holding a path block inside the section, or null. */
    @Nullable
    UUID ownerIn(RailNetwork.Section section, @Nullable UUID except) {
        for (Map.Entry<Long, UUID> e : tiles.entrySet()) {
            if (!e.getValue().equals(except) && section.positions().contains(e.getKey())) return e.getValue();
        }
        for (Map.Entry<CurveRiding.PieceKey, UUID> e : pieces.entrySet()) {
            if (!e.getValue().equals(except) && section.pieces().contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    // ------------------------------------------------------------------ reserving

    /**
     * Tries to reserve a path for the train of {@code cart}, which stands on the path signal at {@code signal}
     * travelling in {@code dir}. Returns the first block of the new path (where the signal is "cleared" to), or
     * null if no free path exists yet.
     */
    @Nullable
    public BlockPos tryReserve(ServerLevel level, AbstractMinecart cart, BlockPos signal, Direction dir) {
        UUID train = Trains.trainId(cart);
        TrainState ts = Trains.state(cart);
        ScheduleEntry entry = ts == null ? null : ts.current();
        String target = entry == null || entry.station().isEmpty() ? null : entry.station();

        RailGeometry.Step first = RailGeometry.next(level, signal, dir, false);
        if (first == null) return null;
        List<Elem> out = new ArrayList<>();
        List<Plan> plans = new ArrayList<>();
        if (!search(level, first, train, target, out, plans, new HashSet<>(), 0)) return null;

        TrainPath path = paths.computeIfAbsent(train, t -> new TrainPath(t, cart.getUUID(), level.getGameTime()));
        path.anchor = cart.getUUID();
        path.created = level.getGameTime();
        path.seen.clear(); // every car passes this signal again on the new part of the path
        for (Elem e : out) {
            path.elems.add(e);
            if (e.piece() != null) pieces.put(e.piece(), train);
            else tiles.put(e.pos(), train);
        }
        for (Plan p : plans) net.planTrain(train, p.junction(), p.enteredFrom(), p.exit());
        return first.pos();
    }

    /** Depth-first search for a free path from {@code step}; fills {@code out} and {@code plans} on success. */
    private boolean search(ServerLevel level, RailGeometry.Step step, UUID train, @Nullable String target,
                           List<Elem> out, List<Plan> plans, Set<Long> visited, int length) {
        while (true) {
            if (step == null) return true; // end of the line: a safe place to stop
            if (length > MAX_LENGTH) return true;
            BlockPos pos = step.pos();
            if (!visited.add(pos.asLong() * 8 + step.enteredFrom().get2DDataValue())) return true; // closed loop
            if (blocked(level, pos, train)) return false;
            BlockState state = level.getBlockState(pos);
            Direction travel = step.enteredFrom().getOpposite();

            if (state.getBlock() instanceof SignalRailBlock) {
                if (!SignalRailBlock.routable(state, travel)) return false;
                out.add(Elem.of(pos));
                if (SignalRailBlock.guards(state, travel)) return true; // the front of a signal: wait here
                // passing a path signal from the back: carry on
                step = RailGeometry.next(level, pos, travel, false);
                length++;
                continue;
            }

            if (Nodes.isNode(level, pos)) {
                out.add(Elem.of(pos));
                Direction entered = step.enteredFrom();
                for (Direction exit : exitOrder(level, pos, state, entered, target)) {
                    int mark = out.size(), planMark = plans.size();
                    plans.add(new Plan(pos.immutable(), entered, exit));
                    Switches.Leave leave = Nodes.leave(level, pos, exit);
                    RailGeometry.Step next = leave == null ? null : leave.step();
                    boolean free = true;
                    if (leave != null) for (var piece : leave.pieces()) {
                        // a switch's branch is a curve: its pieces are part of the path
                        UUID other = pieces.get(piece);
                        if ((other != null && !other.equals(train)) || CurveRiding.occupant(piece, train, level) != null) { free = false; break; }
                        out.add(Elem.of(piece));
                    }
                    if (free && search(level, next, train, target, out, plans, visited, length + 1 + (leave == null ? 0 : (int) Math.round(leave.length())))) return true;
                    truncate(out, mark);
                    truncate(plans, planMark);
                }
                out.remove(out.size() - 1);
                return false;
            }

            out.add(Elem.of(pos));
            RailShape shape = RailGeometry.shapeAt(level, pos);
            if (shape == null) return true;
            RailGeometry.Exit exitSide = null;
            for (RailGeometry.Exit ex : RailGeometry.exits(shape)) if (ex.side() != step.enteredFrom()) exitSide = ex;
            if (exitSide == null || !RailGeometry.hasSide(shape, step.enteredFrom())) return true;

            if (state.getBlock() instanceof TrackAnchorBlock) {
                var f = Curves.follow(level, pos, EndDir.of(exitSide.side()));
                if (f != null) {
                    for (var piece : f.pieces()) {
                        UUID other = pieces.get(piece);
                        if ((other != null && !other.equals(train)) || CurveRiding.occupant(piece, train, level) != null) return false;
                        out.add(Elem.of(piece));
                    }
                    length += (int) Math.round(f.length());
                    step = new RailGeometry.Step(f.end(), f.enteredFrom());
                    continue;
                }
            }
            step = RailGeometry.next(level, pos, exitSide.side(), exitSide.up());
            length++;
        }
    }

    private static <T> void truncate(List<T> list, int size) {
        while (list.size() > size) list.remove(list.size() - 1);
    }

    /** Exits worth trying at a junction, best first: towards the train's next stop if it has one. */
    private List<Direction> exitOrder(ServerLevel level, BlockPos pos, BlockState state, Direction entered, @Nullable String target) {
        List<Direction> exits = new ArrayList<>(Nodes.exits(level, pos, entered));
        if (exits.size() <= 1) return exits;
        if (target != null) {
            Map<Direction, Integer> costs = net.routeCosts(pos, entered, target);
            if (!costs.isEmpty()) {
                List<Direction> reach = new ArrayList<>(costs.keySet());
                reach.retainAll(exits);
                reach.sort(Comparator.comparingInt(costs::get));
                if (!reach.isEmpty()) return reach;
            }
        }
        return List.of(JunctionRouting.predictExit(level, pos, state, null, null, entered, null));
    }

    /** True if the block is reserved or occupied by another train. */
    private boolean blocked(ServerLevel level, BlockPos pos, UUID train) {
        UUID other = tiles.get(pos.asLong());
        if (other != null && !other.equals(train)) return true;
        if (net.blockReservedByOther(pos.asLong(), train)) return true;
        for (AbstractMinecart cart : level.getEntitiesOfClass(AbstractMinecart.class, new AABB(pos).inflate(0.1, 0.6, 0.1))) {
            if (cart.isRemoved() || Trains.ignored(cart)) continue;
            BlockPos p = cart.blockPosition();
            if (!p.equals(pos) && !p.below().equals(pos) && !p.above().equals(pos)) continue;
            if (!Trains.trainId(cart).equals(train)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ giving blocks back

    /** Called every server tick: gives back the blocks each train has completely left. */
    public void tick(ServerLevel level) {
        if (paths.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<TrainPath> it = paths.values().iterator();
        while (it.hasNext()) {
            TrainPath path = it.next();
            Entity e = level.getEntity(path.anchor);
            if (!(e instanceof AbstractMinecart anchor) || anchor.isRemoved()) {
                if (now - path.created > 40) {
                    releaseAll(path);
                    it.remove();
                }
                continue;
            }
            int min = Integer.MAX_VALUE;
            boolean someStillBehind = false;
            for (AbstractMinecart car : Trains.cars(anchor)) {
                int idx = indexOf(path, car);
                if (idx >= 0) {
                    min = Math.min(min, idx);
                    path.seen.add(car.getUUID());
                } else if (!path.seen.contains(car.getUUID())) {
                    someStillBehind = true; // not on the path yet: it will still roll over the first blocks
                }
            }
            if (min == Integer.MAX_VALUE) {
                if (path.entered || now - path.created > UNUSED_TIMEOUT) {
                    releaseAll(path);
                    it.remove();
                }
                continue;
            }
            path.entered = true;
            if (someStillBehind) continue;
            for (int i = 0; i < min; i++) release(path, path.elems.get(i));
            if (min > 0) path.elems.subList(0, min).clear();
        }
    }

    private int indexOf(TrainPath path, AbstractMinecart car) {
        var ride = CurveRiding.ride(car);
        if (ride != null) {
            CurveRiding.PieceKey key = ride.key();
            for (int i = 0; i < path.elems.size(); i++) if (key.equals(path.elems.get(i).piece())) return i;
            return -1;
        }
        BlockPos p = car.blockPosition();
        long a = p.asLong(), b = p.below().asLong(), c = p.above().asLong();
        for (int i = 0; i < path.elems.size(); i++) {
            Elem el = path.elems.get(i);
            if (el.piece() == null && (el.pos() == a || el.pos() == b || el.pos() == c)) return i;
        }
        return -1;
    }

    private void release(TrainPath path, Elem e) {
        if (e.piece() != null) pieces.remove(e.piece(), path.train);
        else tiles.remove(e.pos(), path.train);
    }

    private void releaseAll(TrainPath path) {
        for (Elem e : path.elems) release(path, e);
        path.elems.clear();
    }

    /** Gives back everything a train holds (it was removed, or its path is no longer valid). */
    public void releaseTrain(UUID train) {
        TrainPath p = paths.remove(train);
        if (p != null) releaseAll(p);
    }

    public void clear() {
        tiles.clear();
        pieces.clear();
        paths.clear();
    }
}
