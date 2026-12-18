package dev.travelboy.travelersrailways.board;

import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.rail.RailGeometry;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.StationNames;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.schedule.Timetable;
import net.minecraft.world.entity.Entity;
import dev.travelboy.travelersrailways.stock.CarPart;
import dev.travelboy.travelersrailways.stock.Train;
import dev.travelboy.travelersrailways.stock.TrainCar;
import dev.travelboy.travelersrailways.stock.TrainRegistry;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import java.util.*;

/**
 * What a Station Board shows. Only the top-left board of a joined board works it out (every two seconds) and keeps
 * it; the client draws it across the whole board. Lines starting with "#" are the title, with ">" a heading, with "+"
 * a train coming to this station, with "*" a train's next stops. "@@t@@" in a line is a game time the client counts
 * down to (so the timers tick every second between updates).
 */
public class StationBoardBlockEntity extends BlockEntity {
    private List<String> lines = List.of();

    public StationBoardBlockEntity(BlockPos pos, BlockState state) {
        super(BoardRegistry.BOARD_BE.get(), pos, state);
    }

    public List<String> lines() {
        return lines;
    }

    void serverTick(ServerLevel level) {
        int every = dev.travelboy.travelersrailways.api.RailSettings.get("stationBoardRefreshTicks").intValue();
        if (level.getGameTime() % every != Math.floorMod(worldPosition.asLong(), every)) return;
        Direction facing = getBlockState().getValue(StationBoardBlock.FACING);
        if (!StationBoardBlock.master(level, worldPosition, facing).equals(worldPosition)) {
            if (!lines.isEmpty()) update(List.of());
            return;
        }
        List<String> next = compose(level);
        if (!next.equals(lines)) update(next);
    }

    private void update(List<String> next) {
        lines = List.copyOf(next);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ------------------------------------------------------------------ what to show

    private List<String> compose(ServerLevel level) {
        List<String> out = new ArrayList<>();
        StationBlockEntity station = nearestStation(level);
        if (station == null) {
            out.add("#" + Component.translatable("travelersrailways.board.no_station").getString());
            out.add(Component.translatable("travelersrailways.board.place_near").getString());
            return out;
        }
        String here = station.getStationName();
        out.add("#" + here);
        Map<String, BlockPos> network = stations(level, station.getBlockPos());
        if (network.keySet().stream().noneMatch(n -> n.equalsIgnoreCase(here))) {
            Map<String, BlockPos> withHere = new LinkedHashMap<>();
            withHere.put(here, station.getBlockPos());
            withHere.putAll(network);
            network = withHere;
        }
        out.add(">" + Component.translatable("travelersrailways.board.trains").getString());
        record Row(long order, List<String> lines) {}
        List<Row> rows = new ArrayList<>();
        long now = level.getGameTime();
        for (Train t : TrainRegistry.get(level).all()) {
            List<TrainCar> cars = t.resolve(level);
            if (cars == null || cars.isEmpty()) continue;
            TrainState state = Trains.state(cars.get(0));
            ScheduleEntry entry = state == null ? null : state.current();
            if (entry == null || entry.station().isEmpty()) continue;
            Map<String, BlockPos> net = network;
            if (net.keySet().stream().noneMatch(n -> StationNames.matches(entry.station(), n))) continue;
            String name = t.name().isEmpty() ? describe(cars) : t.name();
            List<Stop> stops = upcoming(state, cars.get(0), net, now);
            long hereAt = Long.MAX_VALUE;
            for (Stop st : stops) if (st.at() >= 0 && StationNames.matches(st.station(), here)) { hereAt = st.at(); break; }
            StringBuilder line = new StringBuilder();
            for (Stop st : stops) {
                if (line.length() > 0) line.append("  ");
                line.append(st.station()).append(' ').append(st.at() < 0 ? "?" : st.at() <= now && st.waiting()
                    ? Component.translatable("travelersrailways.board.now").getString() : "@@" + st.at() + "@@");
            }
            // a train coming here is listed first (soonest first), in green; then the rest, soonest stop first
            boolean comingHere = hereAt != Long.MAX_VALUE;
            long first = stops.isEmpty() || stops.get(0).at() < 0 ? Long.MAX_VALUE / 2 : stops.get(0).at();
            rows.add(new Row(comingHere ? hereAt : Long.MAX_VALUE / 2 + first, List.of((comingHere ? "+" : "") + name, "*" + line)));
        }
        rows.sort(Comparator.comparingLong(Row::order));
        if (rows.isEmpty()) out.add(Component.translatable("travelersrailways.board.no_trains").getString());
        for (int i = 0; i < Math.min(8, rows.size()); i++) out.addAll(rows.get(i).lines());
        out.add(">" + Component.translatable("travelersrailways.board.stations").getString());
        out.add(String.join(", ", network.keySet()));
        return out;
    }

    /** One of a train's next stops: when it gets there (game time, -1 if it can't tell yet), and if it is there now. */
    public record Stop(String station, long at, boolean waiting) {}

    /** Most stops a train's timers are shown for (its whole schedule, once round, up to this many). */
    private static final int MAX_STOPS = 6;

    /**
     * When the train gets to each of its next stops, from how long it took on its earlier runs (each leg between two
     * stops, and each wait at a stop). A leg it hasn't run yet is guessed from the distance, at a little under top
     * speed, where both ends are known; after a stop it can't tell, the rest are unknown too.
     */
    public static List<Stop> upcoming(TrainState state, TrainCar lead, Map<String, BlockPos> places, long now) {
        List<ScheduleEntry> entries = state.schedule().entries();
        Entity carrier = state.carrier();
        int n = entries.size(), index = state.index();
        int count = Math.min(MAX_STOPS, state.schedule().loop() ? n : n - index);
        List<Stop> stops = new ArrayList<>();
        String at = Timetable.at(carrier);
        long time;
        String prev;
        BlockPos prevPos;
        ScheduleEntry first = entries.get(index);
        if (at != null && first.matches(at)) {
            // standing at its stop: it is there now, and leaves once its wait is up
            stops.add(new Stop(first.station(), now, true));
            time = Timetable.arrivedAt(carrier) + dwell(carrier, index, first);
            time = Math.max(time, now);
        } else {
            String from = Timetable.from(carrier);
            int leg = from == null ? -1 : Timetable.leg(carrier, from, first.station());
            if (leg >= 0) time = Math.max(now, Timetable.start(carrier) + leg);
            else {
                BlockPos target = find(places, first.station());
                time = target == null ? -1 : now + guess(lead.position().distanceTo(target.getCenter()));
            }
            stops.add(new Stop(first.station(), time, false));
            if (time >= 0) time += dwell(carrier, index, first);
        }
        prev = first.station();
        prevPos = find(places, prev);
        for (int k = 1; k < count; k++) {
            int i = (index + k) % n;
            ScheduleEntry e = entries.get(i);
            BlockPos pos = find(places, e.station());
            if (time >= 0) {
                int leg = Timetable.leg(carrier, prev, e.station());
                if (leg >= 0) time += leg;
                else if (prevPos != null && pos != null) time += guess(Math.sqrt(prevPos.distSqr(pos)));
                else time = -1;
            }
            stops.add(new Stop(e.station(), time, false));
            if (time >= 0) time += dwell(carrier, i, e);
            prev = e.station();
            prevPos = pos;
        }
        return stops;
    }

    /** Ticks to cover {@code blocks} in a straight line: track winds a little, and trains slow for curves and stops. */
    private static long guess(double blocks) {
        double speed = dev.travelboy.travelersrailways.api.RailSettings.trainTopSpeed() * 0.75;
        return (long) Math.ceil(blocks * 1.2 / Math.max(0.05, speed));
    }

    /** How long the train waits at stop {@code index}: as timed before, else the longest time it is told to wait. */
    private static long dwell(Entity carrier, int index, ScheduleEntry e) {
        int seen = Timetable.dwell(carrier, index);
        if (seen >= 0) return seen;
        int told = 0;
        for (var c : e.conditions()) if (c.type() == dev.travelboy.travelersrailways.schedule.ConditionType.TIME) told = Math.max(told, c.ticks());
        return told;
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos find(Map<String, BlockPos> places, String pattern) {
        for (Map.Entry<String, BlockPos> e : places.entrySet()) if (StationNames.matches(pattern, e.getKey())) return e.getValue();
        return null;
    }

    private static String describe(List<TrainCar> cars) {
        boolean steam = cars.stream().anyMatch(c -> c.part() == CarPart.LOCO_FRONT);
        String kind = Component.translatable(steam ? "travelersrailways.board.steam_train" : "travelersrailways.board.train").getString();
        return kind + " (" + cars.size() + ")";
    }

    private StationBlockEntity nearestStation(ServerLevel level) {
        StationBlockEntity best = null;
        double bestD = Double.MAX_VALUE;
        int r = dev.travelboy.travelersrailways.api.RailSettings.get("stationBoardRange").intValue();
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-r, -6, -r), worldPosition.offset(r, 6, r))) {
            if (level.getBlockEntity(p) instanceof StationBlockEntity st && !st.getStationName().isEmpty()) {
                double d = p.distSqr(worldPosition);
                if (d < bestD) {
                    bestD = d;
                    best = st;
                }
            }
        }
        return best;
    }

    /** Every station reachable along the track from {@code start}, nearest first, with where it is. */
    private static Map<String, BlockPos> stations(ServerLevel level, BlockPos start) {
        RailNetwork net = RailNetwork.get(level);
        LinkedHashMap<String, BlockPos> names = new LinkedHashMap<>();
        Deque<long[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        RailShape shape = RailGeometry.shapeAt(level, start);
        Direction a = shape == RailShape.EAST_WEST ? Direction.EAST : Direction.NORTH;
        queue.add(new long[]{start.asLong(), a.get3DDataValue()});
        queue.add(new long[]{start.asLong(), a.getOpposite().get3DDataValue()});
        for (int guard = 0; guard < 200 && !queue.isEmpty(); guard++) {
            long[] q = queue.poll();
            BlockPos from = BlockPos.of(q[0]);
            Direction side = Direction.from3DDataValue((int) q[1]);
            if (!seen.add(q[0] * 8 + q[1])) continue;
            RailNetwork.Edge e = net.edge(from, side);
            if (e == null) continue;
            for (RailNetwork.StationHit hit : e.stations()) if (!hit.name().isEmpty()) names.putIfAbsent(hit.name(), hit.pos());
            if (e.endJunction() != null) {
                for (Direction d : dev.travelboy.travelersrailways.rail.Nodes.exits(level, e.endJunction(), e.endEnteredFrom())) {
                    queue.add(new long[]{e.endJunction().asLong(), d.get3DDataValue()});
                }
            }
            if (names.size() >= 40) break;
        }
        return names;
    }

    // ------------------------------------------------------------------ saving and syncing

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (String l : lines) list.add(StringTag.valueOf(l));
        tag.put("Lines", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        List<String> l = new ArrayList<>();
        for (Tag t : tag.getList("Lines", Tag.TAG_STRING)) l.add(t.getAsString());
        lines = List.copyOf(l);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
