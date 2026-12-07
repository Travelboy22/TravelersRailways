package dev.travelboy.travelersrailways.stock;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Every Traveler's Railways train of one dimension. Saved with the world. */
public final class TrainRegistry extends SavedData {
    private static final String NAME = "travelersrailways_trains";

    private final Map<UUID, Train> trains = new LinkedHashMap<>();

    public static TrainRegistry get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(TrainRegistry::new, TrainRegistry::load, null), NAME);
    }

    @Nullable
    public Train train(UUID id) {
        return trains.get(id);
    }

    @Nullable
    public static Train of(TrainCar car) {
        return car.train();
    }

    public Collection<Train> all() {
        return Collections.unmodifiableCollection(trains.values());
    }

    void add(Train t, List<TrainCar> cars) {
        trains.put(t.id, t);
        for (TrainCar c : cars) c.trainId = t.id;
        setDirty();
    }

    void remove(Train t) {
        trains.remove(t.id);
        setDirty();
    }

    public void tick(ServerLevel level) {
        if (trains.isEmpty()) return;
        for (Train t : new ArrayList<>(trains.values())) {
            if (trains.get(t.id) != t) continue;
            try {
                t.tick(level);
            } catch (RuntimeException e) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Train {} failed to tick", t.id, e);
                t.speed = 0;
            }
        }
        setDirty();
    }

    /** The speed a train's leading car should ride a curve piece at, or null if the cart is not a leading car. */
    @Nullable
    public static Double controlledSpeed(AbstractMinecart cart) {
        if (!(cart instanceof TrainCar car) || !(car.level() instanceof ServerLevel)) return null;
        Train t = car.train();
        if (t == null || !t.isLeader(car)) return null;
        return t.speed;
    }

    // ------------------------------------------------------------------ building trains

    /** A new train of the given cars (front first) standing on {@code path} (front first). */
    Train create(List<TrainCar> cars, List<Double> offsets, Trail path, Vec3 forward) {
        Train t = new Train(UUID.randomUUID());
        for (int i = 0; i < cars.size(); i++) {
            t.cars.add(cars.get(i).getUUID());
            t.offsets.add(offsets.get(i));
        }
        t.trail = path;
        t.heading = forward;
        add(t, cars);
        return t;
    }

    /** A car whose train is unknown (data lost or copied): it becomes a train of its own. */
    void adopt(TrainCar car) {
        float yaw = car.yaw();
        Vec3 fwd = new Vec3(Math.cos(Math.toRadians(yaw)), 0, Math.sin(Math.toRadians(yaw)));
        create(List.of(car), List.of(0.0), Trail.through(List.of(car.position())), fwd);
    }

    /** Offsets of positions along a path through them. */
    static List<Double> offsetsAlong(List<Vec3> positions) {
        List<Double> out = new ArrayList<>();
        double d = 0;
        for (int i = 0; i < positions.size(); i++) {
            if (i > 0) d += positions.get(i).distanceTo(positions.get(i - 1));
            out.add(d);
        }
        return out;
    }

    // ------------------------------------------------------------------ losing cars

    /** A car was killed or discarded: the train closes up into the parts on either side. */
    void carRemoved(TrainCar car) {
        if (car.trainId == null || !(car.level() instanceof ServerLevel level)) return;
        Train t = trains.get(car.trainId);
        if (t == null || t.dissolving) return;
        int i = t.cars.indexOf(car.getUUID());
        if (i < 0) return;
        Set<Integer> gone = new HashSet<>();
        gone.add(i);
        partition(level, t, gone);
    }

    /** A ready-made vehicle was broken: remove all its cars, drop the item and the contents. */
    void breakVehicle(TrainCar hit, boolean drop) {
        if (!(hit.level() instanceof ServerLevel level)) return;
        Train t = hit.train();
        List<TrainCar> cars = new ArrayList<>();
        if (t != null) {
            List<TrainCar> list = t.resolve(level);
            if (list != null) for (TrainCar c : list) if (c.vehicleId.equals(hit.vehicleId)) cars.add(c);
        }
        if (cars.isEmpty()) cars.add(hit);
        if (drop) {
            hit.spawnAtLocation(hit.vehicleItem());
        }
        for (TrainCar c : cars) {
            Containers.dropContents(level, c.blockPosition(), c);
            c.clearContent();
        }
        if (t != null) {
            Set<Integer> gone = new HashSet<>();
            for (TrainCar c : cars) gone.add(t.cars.indexOf(c.getUUID()));
            t.dissolving = true;
            for (TrainCar c : cars) {
                c.ejectPassengers();
                c.discard();
            }
            t.dissolving = false;
            partition(level, t, gone);
        } else {
            hit.ejectPassengers();
            hit.discard();
        }
    }

    /** Replaces a train by the runs of cars between the removed ones. */
    void partition(ServerLevel level, Train t, Set<Integer> gone) {
        Trail path = t.pathFront();
        Vec3 fwd = t.forward();
        remove(t);
        List<Integer> run = new ArrayList<>();
        for (int i = 0; i <= t.cars.size(); i++) {
            if (i < t.cars.size() && !gone.contains(i)) {
                run.add(i);
                continue;
            }
            if (!run.isEmpty()) {
                List<TrainCar> cars = new ArrayList<>();
                boolean ok = true;
                for (int k : run) {
                    if (level.getEntity(t.cars.get(k)) instanceof TrainCar c && !c.isRemoved()) cars.add(c);
                    else ok = false;
                }
                if (ok && !cars.isEmpty()) {
                    double start = t.offsets.get(run.get(0)), end = t.offsets.get(run.get(run.size() - 1));
                    List<Double> offs = new ArrayList<>();
                    for (int k : run) offs.add(t.offsets.get(k) - start);
                    Trail p = path.slice(start, Math.max(start, end), fwd);
                    create(cars, offs, p, fwd).name = t.name;
                } else if (!cars.isEmpty()) {
                    for (TrainCar c : cars) adopt(c);
                }
                run.clear();
            }
        }
    }

    // ------------------------------------------------------------------ coupling

    public enum CoupleResult { OK, SAME_TRAIN, MOVING, TOO_FAR, NOT_LOADED, BLOCKED }

    /** Joins the trains of two cars. The ends of the two trains that are closest to each other are coupled. */
    public CoupleResult couple(ServerLevel level, TrainCar a, TrainCar b) {
        Train ta = a.train(), tb = b.train();
        if (ta == null || tb == null) return CoupleResult.NOT_LOADED;
        if (ta == tb) return CoupleResult.SAME_TRAIN;
        if (ta.speed > 0.01 || tb.speed > 0.01) return CoupleResult.MOVING;
        List<TrainCar> la = ta.resolve(level), lb = tb.resolve(level);
        if (la == null || lb == null) return CoupleResult.NOT_LOADED;

        boolean bestFrontA = false, bestFrontB = false;
        double best = Double.MAX_VALUE;
        for (int ea = 0; ea < 2; ea++) for (int eb = 0; eb < 2; eb++) {
            TrainCar ca = ea == 0 ? la.get(0) : la.get(la.size() - 1);
            TrainCar cb = eb == 0 ? lb.get(0) : lb.get(lb.size() - 1);
            double d = ca.position().distanceTo(cb.position());
            if (d < best) {
                best = d;
                bestFrontA = ea == 0;
                bestFrontB = eb == 0;
            }
        }
        if (best > dev.travelboy.travelersrailways.api.RailSettings.get("couplerReach").doubleValue()) return CoupleResult.TOO_FAR;
        if (!dev.travelboy.travelersrailways.api.RailEvents.coupling(level, a, b)) return CoupleResult.BLOCKED;

        Side sa = new Side(ta, la), sb = new Side(tb, lb);
        // a one-car train has its front and back on the same car: which end touches is where the other train is
        TrainCar endA = bestFrontA ? la.get(0) : la.get(la.size() - 1), endB = bestFrontB ? lb.get(0) : lb.get(lb.size() - 1);
        if (la.size() == 1) bestFrontA = endB.position().subtract(endA.position()).dot(sa.forward) > 0;
        if (lb.size() == 1) bestFrontB = endA.position().subtract(endB.position()).dot(sb.forward) > 0;
        if (bestFrontA) sa.flip(); // now A's back touches
        if (!bestFrontB) sb.flip(); // now B's front touches
        double gap = Math.max(1.0, Math.min(3.0, best));

        List<TrainCar> cars = new ArrayList<>(sa.cars);
        cars.addAll(sb.cars);
        List<Double> offs = new ArrayList<>(sa.offsets);
        double base = sa.length() + gap;
        for (double o : sb.offsets) offs.add(base + o);
        Trail path = sa.path.copy();
        path.append(sb.path);
        Vec3 fwd = sa.forward;

        // the train runs the way its first engine faces
        for (TrainCar c : cars) {
            if (!c.hasControls()) continue;
            if (c.flipped) {
                Side all = new Side(cars, offs, path, fwd);
                all.flip();
                cars = all.cars;
                offs = all.offsets;
                path = all.path;
                fwd = all.forward;
            }
            break;
        }
        remove(ta);
        remove(tb);
        create(cars, offs, path, fwd).name = !ta.name.isEmpty() ? ta.name : tb.name;
        return CoupleResult.OK;
    }

    /** Splits a standing train behind the vehicle of {@code car} (or in front of it, if it is the last one). */
    public boolean uncouple(ServerLevel level, TrainCar car) {
        Train t = car.train();
        if (t == null || t.speed > 0.01) return false;
        List<TrainCar> list = t.resolve(level);
        if (list == null) return false;
        int i = t.cars.indexOf(car.getUUID());
        int cut = -1;
        for (int k = i + 1; k < list.size(); k++) if (!list.get(k).vehicleId.equals(car.vehicleId)) {
            cut = k;
            break;
        }
        if (cut < 0) for (int k = i - 1; k >= 0; k--) if (!list.get(k).vehicleId.equals(car.vehicleId)) {
            cut = k + 1;
            break;
        }
        if (cut <= 0) return false;
        Trail path = t.pathFront();
        Vec3 fwd = t.forward();
        remove(t);
        List<Double> front = new ArrayList<>(t.offsets.subList(0, cut));
        List<Double> back = new ArrayList<>();
        double start = t.offsets.get(cut);
        for (int k = cut; k < list.size(); k++) back.add(t.offsets.get(k) - start);
        create(new ArrayList<>(list.subList(0, cut)), front, path.slice(0, front.get(front.size() - 1), fwd), fwd);
        create(new ArrayList<>(list.subList(cut, list.size())), back, path.slice(start, t.length(), fwd), fwd);
        return true;
    }

    /** One train's cars and path seen front to back, which can be turned round. */
    private static final class Side {
        List<TrainCar> cars;
        List<Double> offsets;
        Trail path;
        Vec3 forward;

        Side(Train t, List<TrainCar> list) {
            this(new ArrayList<>(list), new ArrayList<>(t.offsets), t.pathFront(), t.forward());
        }

        Side(List<TrainCar> cars, List<Double> offsets, Trail path, Vec3 forward) {
            this.cars = new ArrayList<>(cars);
            this.offsets = new ArrayList<>(offsets);
            this.path = path;
            this.forward = forward;
        }

        double length() {
            return offsets.isEmpty() ? 0 : offsets.get(offsets.size() - 1);
        }

        void flip() {
            double len = length();
            Collections.reverse(cars);
            List<Double> o = new ArrayList<>();
            for (int i = offsets.size() - 1; i >= 0; i--) o.add(len - offsets.get(i));
            offsets = o;
            path = path.reversed(len, forward);
            forward = forward.reverse();
            for (TrainCar c : cars) c.flip();
        }
    }

    // ------------------------------------------------------------------ saving

    private TrainRegistry() {
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Train t : trains.values()) list.add(t.save());
        tag.put("trains", list);
        return tag;
    }

    private static TrainRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        TrainRegistry r = new TrainRegistry();
        for (Tag e : tag.getList("trains", Tag.TAG_COMPOUND)) {
            try {
                Train t = Train.load((CompoundTag) e);
                if (!t.cars.isEmpty()) r.trains.put(t.id, t);
            } catch (RuntimeException ex) {
                dev.travelboy.travelersrailways.TravelersRailways.LOGGER.error("Could not load a train", ex);
            }
        }
        return r;
    }

    /** Ejects passengers and removes the train's cars without splitting or drops (used when taking a train apart). */
    void dissolve(Train t, List<TrainCar> cars) {
        t.dissolving = true;
        for (TrainCar c : cars) {
            c.ejectPassengers();
            c.clearContent();
            c.discard();
        }
        remove(t);
    }

    static boolean isTrainEntity(Entity e) {
        return e instanceof TrainCar;
    }
}
