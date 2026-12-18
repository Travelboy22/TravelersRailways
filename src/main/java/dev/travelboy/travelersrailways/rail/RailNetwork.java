package dev.travelboy.travelersrailways.rail;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.schedule.StationNames;
import dev.travelboy.travelersrailways.train.Trains;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * The rail network of one level, built lazily by following rails from junctions and signals.
 * Every cached result is dropped as soon as a rail anywhere is placed, broken or reshaped, or a block on a
 * cached rail position changes.
 */
public final class RailNetwork {
    private static final Map<Level, RailNetwork> NETWORKS = new WeakHashMap<>();

    public static synchronized RailNetwork get(Level level) {
        return NETWORKS.computeIfAbsent(level, l -> new RailNetwork(l));
    }

    public static synchronized void clearAll() {
        NETWORKS.clear();
    }

    private final Level level;
    private long version;
    private final LongOpenHashSet knownRails = new LongOpenHashSet();
    private final Map<Long, Edge> edges = new HashMap<>();
    private final Map<RouteKey, Optional<Direction>> routes = new HashMap<>();
    private final Map<Long, Section> sections = new HashMap<>();
    private final Map<Long, Reservation> reservations = new HashMap<>();
    private final Map<UUID, CartDecision> cartDecisions = new HashMap<>();
    private final Map<TrainKey, TrainDecision> trainDecisions = new HashMap<>();
    private long lastCleanup;

    private RailNetwork(Level level) {
        this.level = level;
    }

    public long version() {
        return version;
    }

    /** Drops every cached path. Called when the rail layout (or a station name) changes. */
    public void invalidate() {
        version++;
        knownRails.clear();
        edges.clear();
        routes.clear();
        routeCostCache.clear();
        sections.clear();
    }

    /** Block change hook: invalidates when a rail changed or a block on a known rail position changed. */
    public void onBlockChanged(BlockPos pos, BlockState newState) {
        if (RailGeometry.isRail(newState) || knownRails.contains(pos.asLong())) invalidate();
    }

    // ------------------------------------------------------------------ edges

    /** A stretch of rail from a junction exit up to the next junction (or a dead end). */
    public record Edge(List<StationHit> stations, @Nullable BlockPos endJunction, @Nullable Direction endEnteredFrom, int length) {}

    public record StationHit(BlockPos pos, String name, int distance) {}

    private static long edgeKey(BlockPos pos, Direction side) {
        return pos.asLong() * 31 + side.get3DDataValue();
    }

    /**
     * Follows the rails leaving {@code start} through {@code side} until the next junction or the end of the line.
     * A signal passed from its back side ends the edge too (that way is closed for routing).
     */
    public Edge edge(BlockPos start, Direction side) {
        long key = edgeKey(start, side);
        Edge cached = edges.get(key);
        if (cached != null) return cached;
        Edge e = walk(level, start, side, knownRails);
        edges.put(key, e);
        return e;
    }

    static Edge walk(BlockGetter level, BlockPos start, Direction side, LongOpenHashSet seen) {
        List<StationHit> stations = new ArrayList<>();
        int max = RailSettings.maxEdgeLength();
        RailGeometry.Step step;
        int length = 0;
        if (Nodes.isNode(level, start)) {
            // leaving a junction or switch along one of its ways (a switch's branch may be a curve)
            Switches.Leave l = Nodes.leave(level, start, side);
            step = l == null ? null : l.step();
            if (l != null) length += (int) Math.round(l.length());
        } else {
            step = RailGeometry.next(level, start, side, false);
        }
        while (step != null && length < max) {
            length++;
            BlockPos pos = step.pos();
            seen.add(pos.asLong());
            BlockState state = level.getBlockState(pos);
            if (Nodes.isNode(level, pos)) {
                return new Edge(stations, pos.immutable(), step.enteredFrom(), length);
            }
            // One-way signals: trains never route through a signal from its back side.
            if (state.getBlock() instanceof SignalRailBlock && !SignalRailBlock.routable(state, step.enteredFrom().getOpposite())) {
                break;
            }
            if (state.getBlock() instanceof StationRailBlock && level.getBlockEntity(pos) instanceof StationBlockEntity be && !be.getStationName().isEmpty()) {
                stations.add(new StationHit(pos.immutable(), be.getStationName(), length));
            }
            RailShape shape = RailGeometry.shapeAt(level, pos);
            if (shape == null) break;
            RailGeometry.Exit out = null;
            for (RailGeometry.Exit ex : RailGeometry.exits(shape)) if (ex.side() != step.enteredFrom()) out = ex;
            if (out == null || !RailGeometry.hasSide(shape, step.enteredFrom())) break;
            if (pos.equals(start)) break; // closed loop without junctions
            if (state.getBlock() instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlock) {
                var f = dev.travelboy.travelersrailways.curve.Curves.follow(level, pos, dev.travelboy.travelersrailways.curve.EndDir.of(out.side()));
                if (f != null) {
                    length += (int) Math.round(f.length()) - 1;
                    step = new RailGeometry.Step(f.end(), f.enteredFrom());
                    continue;
                }
            }
            step = RailGeometry.next(level, pos, out.side(), out.up());
        }
        return new Edge(stations, null, null, length);
    }

    // ------------------------------------------------------------------ routing

    private record RouteKey(long junction, Direction enteredFrom, String target) {}

    /**
     * Best exit of a junction for a train that entered through {@code enteredFrom} and wants to reach a station
     * matching {@code target}. Empty if no station with that name can be reached going forward.
     */
    public Optional<Direction> route(BlockPos junction, Direction enteredFrom, String target) {
        RouteKey key = new RouteKey(junction.asLong(), enteredFrom, target.toLowerCase(Locale.ROOT));
        Optional<Direction> cached = routes.get(key);
        if (cached != null) return cached;
        Optional<Direction> result = findRoute(junction, enteredFrom, target);
        routes.put(key, result);
        return result;
    }

    private record Node(int cost, BlockPos junction, Direction enteredFrom, Direction firstExit) {}

    private final Map<RouteKey, Map<Direction, Integer>> routeCostCache = new HashMap<>();

    /**
     * Cost (track length plus junction penalties) of the best route to a station matching {@code target} through
     * each exit of the junction; exits that cannot reach it are missing.
     */
    public Map<Direction, Integer> routeCosts(BlockPos junction, Direction enteredFrom, String target) {
        RouteKey key = new RouteKey(junction.asLong(), enteredFrom, target.toLowerCase(Locale.ROOT));
        Map<Direction, Integer> cached = routeCostCache.get(key);
        if (cached != null) return cached;
        Map<Direction, Integer> result = new EnumMap<>(Direction.class);
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        Set<Long> visited = new HashSet<>();
        int penalty = RailSettings.junctionPenalty();
        int budget = RailSettings.maxRouteJunctions();
        queue.add(new Node(0, junction, enteredFrom, null));
        while (!queue.isEmpty() && budget-- > 0) {
            Node n = queue.poll();
            long vkey = (n.junction().asLong() * 8 + n.enteredFrom().get2DDataValue()) * 8
                + (n.firstExit() == null ? 7 : n.firstExit().get2DDataValue());
            if (!visited.add(vkey)) continue;
            for (Direction exit : Nodes.exits(level, n.junction(), n.enteredFrom())) {
                Direction first = n.firstExit() == null ? exit : n.firstExit();
                Edge e = edge(n.junction(), exit);
                for (StationHit hit : e.stations()) {
                    if (StationNames.matches(target, hit.name())) {
                        int c = n.cost() + hit.distance();
                        result.merge(first, c, Math::min);
                        break;
                    }
                }
                if (e.endJunction() != null) {
                    queue.add(new Node(n.cost() + e.length() + penalty, e.endJunction(), e.endEnteredFrom(), first));
                }
            }
        }
        routeCostCache.put(key, result);
        return result;
    }

    private Optional<Direction> findRoute(BlockPos start, Direction enteredFrom, String target) {
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        Set<Long> visited = new HashSet<>();
        int best = Integer.MAX_VALUE;
        Direction bestExit = null;
        int penalty = RailSettings.junctionPenalty();
        int budget = RailSettings.maxRouteJunctions();

        queue.add(new Node(0, start, enteredFrom, null));
        while (!queue.isEmpty() && budget-- > 0) {
            Node n = queue.poll();
            if (n.cost() >= best) break;
            long vkey = n.junction().asLong() * 8 + n.enteredFrom().get2DDataValue();
            if (!visited.add(vkey)) continue;
            for (Direction exit : Nodes.exits(level, n.junction(), n.enteredFrom())) {
                Direction first = n.firstExit() == null ? exit : n.firstExit();
                Edge e = edge(n.junction(), exit);
                for (StationHit hit : e.stations()) {
                    if (StationNames.matches(target, hit.name())) {
                        int c = n.cost() + hit.distance();
                        if (c < best) {
                            best = c;
                            bestExit = first;
                        }
                        break;
                    }
                }
                if (e.endJunction() != null) {
                    queue.add(new Node(n.cost() + e.length() + penalty, e.endJunction(), e.endEnteredFrom(), first));
                }
            }
        }
        return Optional.ofNullable(bestExit);
    }

    /** True if a station matching {@code target} lies ahead of a cart leaving {@code from} through {@code side} before any junction. */
    public boolean stationAhead(BlockPos from, Direction side, String target) {
        for (StationHit h : edge(from, side).stations()) if (StationNames.matches(target, h.name())) return true;
        return false;
    }

    // ------------------------------------------------------------------ junction memory

    private record CartDecision(long pos, RailShape shape, long tick) {}

    private record TrainKey(UUID train, long junction, Direction enteredFrom) {}

    private static final class TrainDecision {
        Direction exit;
        long tick;
        final Set<UUID> passed = new HashSet<>();
        TrainDecision(Direction exit, long tick) { this.exit = exit; this.tick = tick; }
    }

    /** The shape a cart already got while it is still on this junction (it must not change mid-turn). */
    @Nullable
    public RailShape cartDecision(AbstractMinecart cart, BlockPos pos, long now) {
        CartDecision d = cartDecisions.get(cart.getUUID());
        if (d == null || d.pos() != pos.asLong() || now - d.tick() > 4) return null;
        cartDecisions.put(cart.getUUID(), new CartDecision(d.pos(), d.shape(), now));
        return d.shape();
    }

    public void rememberCart(AbstractMinecart cart, BlockPos pos, RailShape shape, long now) {
        cartDecisions.put(cart.getUUID(), new CartDecision(pos.asLong(), shape, now));
        cleanup(now);
    }

    /**
     * The exit an earlier car of the same train took here on this pass, so the following cars take the same way.
     * Returns null for the first car of a new pass (including a car that already passed here before: the train came
     * round again).
     */
    @Nullable
    public Direction trainDecision(UUID train, AbstractMinecart car, BlockPos pos, Direction enteredFrom, long now) {
        TrainDecision d = trainDecisions.get(new TrainKey(train, pos.asLong(), enteredFrom));
        if (d == null || now - d.tick > RailSettings.trainMemoryTicks()) return null;
        if (!d.passed.add(car.getUUID())) return null;
        d.tick = now;
        return d.exit;
    }

    /** The exit this train was sent through here, if it is still passing; changes nothing. */
    @Nullable
    public Direction peekTrainDecision(UUID train, BlockPos pos, Direction enteredFrom, long now) {
        TrainDecision d = trainDecisions.get(new TrainKey(train, pos.asLong(), enteredFrom));
        return d == null || now - d.tick > RailSettings.trainMemoryTicks() ? null : d.exit;
    }

    public void rememberTrain(UUID train, AbstractMinecart car, BlockPos pos, Direction enteredFrom, Direction exit, long now) {
        TrainDecision d = new TrainDecision(exit, now);
        d.passed.add(car.getUUID());
        trainDecisions.put(new TrainKey(train, pos.asLong(), enteredFrom), d);
    }

    private void cleanup(long now) {
        if (now - lastCleanup < 200) return;
        lastCleanup = now;
        cartDecisions.values().removeIf(d -> now - d.tick() > 40);
        trainDecisions.values().removeIf(d -> now - d.tick > RailSettings.trainMemoryTicks());
        reservations.values().removeIf(r -> r.until() < now);
    }

    // ------------------------------------------------------------------ signal sections

    /** The rails between signals: every rail reachable from a signal's exit without crossing another signal. */
    /** A signal at the edge of a section, and the direction a train leaving the section through it travels. */
    public record Boundary(BlockPos pos, Direction travel) {}

    public record Section(long id, LongOpenHashSet positions, @Nullable AABB box, Set<dev.travelboy.travelersrailways.curve.CurveRiding.PieceKey> pieces,
                          List<Boundary> boundaries) {
        public boolean contains(BlockPos pos) {
            return positions.contains(pos.asLong());
        }
    }

    private record Reservation(UUID train, long until, Section section) {}

    public Section section(BlockPos signal, Direction facing) {
        long key = edgeKey(signal, facing);
        Section s = sections.get(key);
        if (s != null) return s;
        s = buildSection(level, signal, facing, knownRails);
        sections.put(key, s);
        return s;
    }

    static Section buildSection(BlockGetter level, BlockPos signal, Direction facing, LongOpenHashSet seen) {
        LongOpenHashSet set = new LongOpenHashSet();
        Set<dev.travelboy.travelersrailways.curve.CurveRiding.PieceKey> pieces = new HashSet<>();
        List<Boundary> boundaries = new ArrayList<>();
        Set<Long> boundarySeen = new HashSet<>();
        ArrayDeque<RailGeometry.Step> queue = new ArrayDeque<>();
        RailGeometry.Step first = RailGeometry.next(level, signal, facing, false);
        if (first != null) queue.add(first);
        int max = RailSettings.maxSectionSize();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        long id = Long.MAX_VALUE;
        while (!queue.isEmpty() && set.size() < max) {
            RailGeometry.Step step = queue.poll();
            BlockPos pos = step.pos();
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SignalRailBlock) { // boundary
                if (pos.equals(signal)) continue; // back at the signal the section starts from
                Direction travel = step.enteredFrom().getOpposite();
                if (boundarySeen.add(pos.asLong() * 8 + travel.get2DDataValue())) boundaries.add(new Boundary(pos.immutable(), travel));
                continue;
            }
            if (!set.add(pos.asLong())) continue;
            seen.add(pos.asLong());
            id = Math.min(id, pos.asLong());
            minX = Math.min(minX, pos.getX()); minY = Math.min(minY, pos.getY()); minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX()); maxY = Math.max(maxY, pos.getY()); maxZ = Math.max(maxZ, pos.getZ());
            if (Nodes.isNode(level, pos)) {
                // a junction or switch: every way out is in the section (a switch's branch may be a curve)
                for (Direction d : Nodes.ways(level, pos)) {
                    Switches.Leave l = Nodes.leave(level, pos, d);
                    if (l == null) continue;
                    pieces.addAll(l.pieces());
                    queue.add(l.step());
                }
                continue;
            }
            RailShape shape = RailGeometry.shapeAt(level, pos);
            if (shape == null) continue;
            for (RailGeometry.Exit ex : RailGeometry.exits(shape)) {
                if (state.getBlock() instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlock) {
                    var f = dev.travelboy.travelersrailways.curve.Curves.follow(level, pos, dev.travelboy.travelersrailways.curve.EndDir.of(ex.side()));
                    if (f != null) {
                        pieces.addAll(f.pieces());
                        queue.add(new RailGeometry.Step(f.end(), f.enteredFrom()));
                        continue;
                    }
                }
                RailGeometry.Step n = RailGeometry.next(level, pos, ex.side(), ex.up());
                if (n != null) queue.add(n);
            }
        }
        if (set.isEmpty()) return new Section(signal.asLong() ^ 0x5EC7_10A1L, set, null, pieces, boundaries);
        AABB box = new AABB(minX, minY - 1, minZ, maxX + 1, maxY + 2, maxZ + 1);
        return new Section(id, set, box, pieces, boundaries);
    }

    /** The train occupying or holding the section, other than {@code except}; null if the section is free for it. */
    @Nullable
    public UUID occupant(Section section, @Nullable UUID except) {
        long now = level.getGameTime();
        Reservation r = reservations.get(section.id());
        if (r != null && r.until() >= now && !r.train().equals(except)) return r.train();
        UUID pathOwner = paths.ownerIn(section, except);
        if (pathOwner != null) return pathOwner;
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            for (var piece : section.pieces()) {
                UUID rider = dev.travelboy.travelersrailways.curve.CurveRiding.occupant(piece, except, server);
                if (rider != null) return rider;
            }
        }
        if (section.box() != null) for (AbstractMinecart cart : level.getEntitiesOfClass(AbstractMinecart.class, section.box())) {
            if (cart.isRemoved() || Trains.ignored(cart)) continue;
            BlockPos p = cart.blockPosition();
            if (!section.contains(p) && !section.contains(p.below())) continue;
            UUID id = Trains.trainId(cart);
            if (!id.equals(except)) return id;
        }
        // a train standing on a signal rail at the far end (waiting there) still occupies the section
        for (Boundary b : section.boundaries()) {
            for (AbstractMinecart cart : level.getEntitiesOfClass(AbstractMinecart.class, new AABB(b.pos()).inflate(0, 1, 0))) {
                if (cart.isRemoved() || Trains.ignored(cart)) continue;
                BlockPos p = cart.blockPosition();
                if (!p.equals(b.pos()) && !p.below().equals(b.pos())) continue;
                UUID id = Trains.trainId(cart);
                if (!id.equals(except)) return id;
            }
        }
        return null;
    }

    /** True if a train (any cart) is actually in the section: riding its curve pieces or standing on its rails. Reservations don't count. */
    public boolean trainIn(Section section) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            for (var piece : section.pieces()) {
                if (dev.travelboy.travelersrailways.curve.CurveRiding.occupant(piece, null, server) != null) return true;
            }
        }
        if (section.box() != null) for (AbstractMinecart cart : level.getEntitiesOfClass(AbstractMinecart.class, section.box())) {
            if (cart.isRemoved() || Trains.ignored(cart)) continue;
            BlockPos p = cart.blockPosition();
            if (section.contains(p) || section.contains(p.below())) return true;
        }
        return false;
    }

    public void reserve(Section section, UUID train) {
        reservations.put(section.id(), new Reservation(train, level.getGameTime() + RailSettings.reservationTicks(), section));
    }

    /** True if a block signal recently let another train into a section containing {@code pos}. */
    public boolean blockReservedByOther(long pos, UUID train) {
        long now = level.getGameTime();
        for (Reservation r : reservations.values()) {
            if (r.until() >= now && !r.train().equals(train) && r.section().positions().contains(pos)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ path signals

    private final PathReservations paths = new PathReservations(this);

    public PathReservations paths() {
        return paths;
    }

    public Level level() {
        return level;
    }

    /** Makes the junction send this train's next car entering from {@code enteredFrom} through {@code exit}. */
    public void planTrain(UUID train, BlockPos junction, Direction enteredFrom, Direction exit) {
        trainDecisions.put(new TrainKey(train, junction.asLong(), enteredFrom), new TrainDecision(exit, level.getGameTime()));
    }
}
