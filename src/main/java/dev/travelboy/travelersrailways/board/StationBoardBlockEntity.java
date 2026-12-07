package dev.travelboy.travelersrailways.board;

import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.rail.RailGeometry;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.StationNames;
import dev.travelboy.travelersrailways.schedule.TrainState;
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
 * a train coming to this station.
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
        List<String> network = stations(level, station.getBlockPos());
        if (!network.contains(here)) network.add(0, here);
        out.add(">" + Component.translatable("travelersrailways.board.trains").getString());
        record Row(int order, String text) {}
        List<Row> rows = new ArrayList<>();
        for (Train t : TrainRegistry.get(level).all()) {
            List<TrainCar> cars = t.resolve(level);
            if (cars == null || cars.isEmpty()) continue;
            TrainState state = Trains.state(cars.get(0));
            ScheduleEntry entry = state == null ? null : state.current();
            if (entry == null || entry.station().isEmpty()) continue;
            String target = entry.station();
            boolean onNetwork = network.stream().anyMatch(n -> StationNames.matches(target, n));
            if (!onNetwork) continue;
            String name = t.name().isEmpty() ? describe(cars) : t.name();
            if (StationNames.matches(target, here)) {
                int d = (int) Math.round(cars.get(0).position().distanceTo(station.getBlockPos().getCenter()));
                String when = d <= 2 && t.speed() < 1.0E-3 ? Component.translatable("travelersrailways.board.at_platform").getString()
                    : Component.translatable("travelersrailways.board.blocks_away", d).getString();
                rows.add(new Row(d, "+" + name + ": " + when));
            } else {
                rows.add(new Row(100000, name + " " + Component.translatable("travelersrailways.board.to", target).getString()));
            }
        }
        rows.sort(Comparator.comparingInt(Row::order));
        if (rows.isEmpty()) out.add(Component.translatable("travelersrailways.board.no_trains").getString());
        for (int i = 0; i < Math.min(8, rows.size()); i++) out.add(rows.get(i).text());
        out.add(">" + Component.translatable("travelersrailways.board.stations").getString());
        out.add(String.join(", ", network));
        return out;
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

    /** Every station reachable along the track from {@code start}, nearest first. */
    private static List<String> stations(ServerLevel level, BlockPos start) {
        RailNetwork net = RailNetwork.get(level);
        LinkedHashSet<String> names = new LinkedHashSet<>();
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
            for (RailNetwork.StationHit hit : e.stations()) names.add(hit.name());
            if (e.endJunction() != null) {
                for (Direction d : RailGeometry.connectedSides(level, e.endJunction())) {
                    if (d != e.endEnteredFrom()) queue.add(new long[]{e.endJunction().asLong(), d.get3DDataValue()});
                }
            }
            if (names.size() >= 40) break;
        }
        names.removeIf(String::isEmpty);
        return new ArrayList<>(names);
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
