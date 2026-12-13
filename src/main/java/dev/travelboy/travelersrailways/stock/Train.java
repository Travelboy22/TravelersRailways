package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.curve.CurveRiding;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * One train: its cars in order, the path its leading car has travelled, and its speed. Ticked once per server tick
 * after the entities have moved: the cars behind the leader are put on the path, then the speed for the next tick
 * is worked out (engine, driver, schedule, and the track ahead).
 */
public final class Train {
    public enum Steer { STRAIGHT, LEFT, RIGHT }

    private static final double CREEP = 0.04;
    private static final double PLAN_FACTOR = 0.75; // brake planning uses 3/4 of the real braking, for a margin

    public static final TicketType<ChunkPos> TICKET = TicketType.create("travelersrailways_train", Comparator.comparingLong(ChunkPos::toLong), 60);

    final UUID id;
    /** Cars from the front of the train to the back. */
    final List<UUID> cars = new ArrayList<>();
    /** Distance of each car behind the front car, along the track. */
    final List<Double> offsets = new ArrayList<>();
    /** Driving towards the back: the last car leads. */
    boolean reversed;
    /** The name the players gave this train with a name tag (empty: none). */
    String name = "";
    Trail trail = new Trail();
    /** Horizontal direction the leading car travels in. */
    Vec3 heading = new Vec3(1, 0, 0);
    double speed;
    long heldTick = -10;
    boolean manual;
    Steer steer = Steer.STRAIGHT;
    int reverseTicks;
    @Nullable UUID disassembler;
    /** Game time until which a second sneak-use packs the train up into items (after taking it apart failed). */
    long packOfferUntil;
    long[] lastChunks = new long[0];
    boolean active;
    /** Set while the train is being taken apart, so removing its cars does not split it. */
    transient boolean dissolving;
    private transient String hud = "";

    Train(UUID id) {
        this.id = id;
    }

    public UUID id() {
        return id;
    }

    public List<UUID> cars() {
        return Collections.unmodifiableList(cars);
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name.strip();
    }

    public double speed() {
        return speed;
    }

    public boolean isReversed() {
        return reversed;
    }

    public Steer steer() {
        return steer;
    }

    public boolean manual() {
        return manual;
    }

    double length() {
        return offsets.isEmpty() ? 0 : offsets.get(offsets.size() - 1);
    }

    int leaderIndex() {
        return reversed ? cars.size() - 1 : 0;
    }

    double distOf(int i) {
        return reversed ? length() - offsets.get(i) : offsets.get(i);
    }

    boolean isLeader(TrainCar car) {
        return !cars.isEmpty() && cars.get(leaderIndex()).equals(car.getUUID());
    }

    /** The leading car runs vanilla rail physics only while the train is moving (standing trains never roll). */
    boolean runsPhysics(TrainCar car) {
        return isLeader(car) && speed > 1.0E-4;
    }

    public void hold(long now) {
        heldTick = now;
        speed = 0;
    }

    public void release() {
        heldTick = -10;
    }

    /** Turns a standing train round, as pressing back does for a driver (tests and scripts). False while it moves. */
    public boolean turnRound() {
        if (speed > 1.0E-4) return false;
        reverse();
        return true;
    }

    /** Sets the train's speed directly (tests and scripts). */
    public void setSpeed(double speed) {
        this.speed = Math.max(0, speed);
    }

    @Nullable
    public List<TrainCar> resolve(ServerLevel level) {
        List<TrainCar> list = new ArrayList<>(cars.size());
        for (UUID u : cars) {
            Entity e = level.getEntity(u);
            if (!(e instanceof TrainCar c) || c.isRemoved()) return null;
            list.add(c);
        }
        return list;
    }

    /** The path from the front car to the back car. */
    Trail pathFront() {
        double len = length();
        return reversed ? trail.reversed(len, heading) : trail.slice(0, len, heading);
    }

    /** Forward direction of the train (towards its front car). */
    Vec3 forward() {
        return reversed ? heading.reverse() : heading;
    }

    /** Whether the train is running (or waiting on its schedule) and so keeps the chunks around it loaded. */
    public boolean keepsChunksLoaded() {
        return active && RailSettings.trainsLoadChunks();
    }

    // ------------------------------------------------------------------ ticking

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        List<TrainCar> list = resolve(level);
        // A leader in a chunk that is loaded but not ticking (no player or ticket near) does not move: treat the train
        // as not loaded. Reading the track there would load the chunk again every tick and keep it from unloading.
        if (list != null && !level.isPositionEntityTicking(list.get(leaderIndex()).blockPosition())) list = null;
        if (list == null) {
            // some cars are not loaded (yet): stand still, and ask for their chunks if the train was running
            if (active && RailSettings.trainsLoadChunks() && now % 20 == 0) {
                for (long c : lastChunks) level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(c), 2, new ChunkPos(c));
            }
            return;
        }
        TrainCar leader = list.get(leaderIndex());
        // Only the leader rides curve pieces; the other cars follow its trail. After the train turns round on a curve
        // the car now in front must take over the ride (and the old leader give its ride up), or the new leader would
        // stand off the rails and the train could not move again.
        for (TrainCar c : list) if (c != leader && CurveRiding.ride(c) != null) CurveRiding.drop(c);
        CurveRiding.Ride ride = CurveRiding.ride(leader);
        if (ride == null && !trail.isEmpty() && trail.get(0).piece() != null) {
            CurveRiding.attach(level, leader, trail.get(0).piece(), heading);
            ride = CurveRiding.ride(leader);
        }
        trail.push(leader.position(), ride == null ? null : ride.key());
        if (trail.size() >= 2) {
            Vec3 d = trail.get(0).pos().subtract(trail.get(1).pos());
            Vec3 h = new Vec3(d.x, 0, d.z);
            if (h.lengthSqr() > 1.0E-6) heading = h.normalize();
        }
        trail.trim(length() + 4);
        place(list, leader);
        control(level, list, leader, now);
        if (speed > 1.0E-4) leader.setDeltaMovement(heading.x * speed, leader.getDeltaMovement().y, heading.z * speed);
        else leader.setDeltaMovement(Vec3.ZERO);
        keepLoaded(level, list, now);
    }

    /** Puts every car behind the leader on the path, and turns every car to face along it. */
    void place(List<TrainCar> list, TrainCar leader) {
        for (int i = 0; i < list.size(); i++) {
            TrainCar c = list.get(i);
            double d = distOf(i);
            if (c != leader) {
                Vec3 p = trail.at(d, heading);
                c.setPos(p.x, p.y, p.z);
                c.setDeltaMovement(Vec3.ZERO);
                CurveRiding.setFollowerPiece(c, trail.pieceAt(d));
                for (Entity passenger : c.getPassengers()) c.positionRider(passenger);
            }
            Vec3 a = trail.at(d - 0.5, heading), b = trail.at(d + 0.5, heading);
            Vec3 f = reversed ? b.subtract(a) : a.subtract(b);
            double h = Math.sqrt(f.x * f.x + f.z * f.z);
            if (h > 1.0E-4) {
                float yaw = (float) Math.toDegrees(Math.atan2(f.z, f.x));
                float pitch = (float) Math.toDegrees(Math.atan2(f.y, h));
                c.setOrientation(yaw, pitch);
            }
            float gap = 0;
            if (i + 1 < list.size()) {
                double g = offsets.get(i + 1) - offsets.get(i);
                if (!list.get(i + 1).vehicleId.equals(c.vehicleId) || g > 1.01) gap = (float) g;
            }
            c.setGap(gap);
        }
    }

    private void control(ServerLevel level, List<TrainCar> list, TrainCar leader, long now) {
        Player driver = null;
        boolean engine = false, steam = false, builtEngine = false;
        for (TrainCar c : list) {
            if (!c.hasControls()) continue;
            engine = true;
            if (c.part() == CarPart.LOCO_CAB) steam = true;
            else builtEngine = true;
            if (driver == null && c.getFirstPassenger() instanceof Player p) driver = p;
        }
        AbstractMinecart carrier = Trains.carrier(new ArrayList<>(list));
        TrainState state = carrier == null ? null : TrainState.get(carrier);
        ScheduleEntry entry = state == null ? null : state.current();

        int input = 0;
        if (driver != null) {
            input = driver.zza > 0.1f ? 1 : driver.zza < -0.1f ? -1 : 0;
            if (driver.xxa > 0.1f) steer = Steer.LEFT;
            else if (driver.xxa < -0.1f) steer = Steer.RIGHT;
            if (input != 0 || driver.xxa != 0) manual = true;
        } else {
            manual = false;
            steer = Steer.STRAIGHT;
        }

        double railMax = leader.getMaxSpeedWithRail();
        CurveRiding.Ride ride = CurveRiding.ride(leader);
        if (ride != null) railMax = ride.piece.type().maxSpeed;
        double top = RailSettings.trainTopSpeed();
        double accel = builtEngine ? RailSettings.trainAcceleration() : RailSettings.steamAcceleration();
        if (!builtEngine) {
            // a modpack's own locomotive has its own top speed and pull: with several, the slowest and weakest decide
            double ownTop = Double.MAX_VALUE, ownAccel = Double.MAX_VALUE;
            for (TrainCar c : list) {
                if (c.part() != CarPart.LOCO_FRONT) continue;
                StockVariant v = c.variant();
                ownTop = Math.min(ownTop, v != null && v.topSpeed != null ? v.topSpeed : top);
                ownAccel = Math.min(ownAccel, v != null && v.acceleration != null ? v.acceleration : accel);
            }
            if (ownTop != Double.MAX_VALUE) top = ownTop;
            if (ownAccel != Double.MAX_VALUE) accel = ownAccel;
        }
        double max = Math.min(top, railMax);
        double brake = RailSettings.trainBraking();

        boolean onTrack = ride != null || TrackScan.railPos(level, leader) != null;
        double target;
        if (disassembler != null) {
            target = alignTarget(level, list, leader);
        } else if (manual) {
            // W drives forwards and S backwards (forwards being the way the train was built or placed): pressing
            // against the way it is moving brakes, and once it stands it sets off the other way
            int want = input == 0 ? 0 : (input > 0) != reversed ? 1 : -1; // +1 the way it is going, -1 against it
            if (want > 0) target = max;
            else if (want < 0) target = 0;
            else target = speed;
            if (want < 0 && speed < 1.0E-4) {
                if (++reverseTicks >= 2) {
                    reverse();
                    reverseTicks = 0;
                    driver.displayClientMessage(Component.translatable(reversed ? "travelersrailways.train.reversing" : "travelersrailways.train.forward"), true);
                }
            } else reverseTicks = 0;
        } else if (entry != null && engine) {
            target = max;
        } else {
            target = 0;
        }
        if (!onTrack) target = 0;

        if ((target > 0 || speed > 0) && onTrack && disassembler == null) {
            double look = (max * max) / (2 * brake * PLAN_FACTOR) + 3;
            TrackScan.Stop stop = TrackScan.ahead(level, leader, Trains.trainId(leader), heading, look, state, !manual);
            if (stop != null) target = Math.min(target, allowed(stop, brake));
        }

        boolean held = heldTick >= now - 1;
        if (held) {
            speed = 0;
        } else if (target > speed) {
            boolean power = builtEngine || (steam && burnFuel(list, true));
            if (power) speed = Math.min(target, speed + accel);
            else speed = Math.max(0, speed - 0.002);
        } else {
            speed = Math.max(target, speed - brake);
        }
        if (steam) {
            boolean running = speed > 1.0E-4 && !held;
            if (running && !builtEngine) burnFuel(list, false);
            for (TrainCar c : list) if (c.part() == CarPart.LOCO_FRONT) c.setLit(running || (target > 0 && !held));
        }
        // a scheduled steam train that has run out of fuel cannot go anywhere: it does not keep its chunks loaded
        boolean canRun = builtEngine || (steam && hasFuel(list));
        active = engine && (speed > 1.0E-4 || driver != null || (entry != null && canRun));
        if (driver != null && now % 5 == 0) showHud(driver, list, entry, held);
        if (disassembler != null && speed < 1.0E-4 && target <= 0) {
            UUID who = disassembler;
            disassembler = null;
            TrainAssembly.disassemble(level, this, list, level.getPlayerByUUID(who));
        }
    }

    /** Highest speed that still lets the train stop at (or creep onto) the given point. */
    private static double allowed(TrackScan.Stop stop, double brake) {
        double d = stop.distance();
        double v = Math.sqrt(2 * brake * PLAN_FACTOR * Math.max(0, d));
        if (stop.creep()) {
            if (d > -0.6) v = Math.max(v, CREEP);
        } else if (d < 0.05) {
            v = 0;
        }
        return v;
    }

    /** While taking a train apart: creep forward until the cars stand in the middle of their rails. */
    private double alignTarget(ServerLevel level, List<TrainCar> list, TrainCar leader) {
        BlockPos rail = TrackScan.railPos(level, leader);
        if (rail == null) return 0;
        Vec3 c = Vec3.atBottomCenterOf(rail);
        double along = (c.x - leader.getX()) * heading.x + (c.z - leader.getZ()) * heading.z;
        if (Math.abs(along) < 0.03 && speed < 0.05) {
            leader.setPos(c.x, leader.getY(), c.z);
            speed = 0;
            return 0;
        }
        double d = along < 0 ? along + 1 : along;
        return Math.max(0.01, Math.min(0.08, Math.sqrt(2 * 0.004 * d)));
    }

    /**
     * Steam: a locomotive with fire in its firebox has power. When the fire is out, it takes a new piece of fuel from
     * its own firebox slots, then from any tender of the train. {@code check} only asks; otherwise one tick of fuel
     * is burnt.
     */
    private boolean burnFuel(List<TrainCar> list, boolean check) {
        boolean any = false;
        for (TrainCar c : list) {
            if (c.part() != CarPart.LOCO_CAB) continue;
            if (c.burn <= 0) {
                int t = Fuel.takeOne(c);
                if (t <= 0) for (TrainCar tender : list) {
                    if (tender.part() != CarPart.TENDER) continue;
                    t = Fuel.takeOne(tender);
                    if (t > 0) break;
                }
                if (t > 0) {
                    c.burn = t;
                    c.burnMax = t;
                }
            }
            if (c.burn > 0) {
                any = true;
                if (!check) c.burn--;
            }
        }
        return any;
    }

    /** Whether a locomotive has fire in its firebox, or there is fuel in a cab or tender. */
    private static boolean hasFuel(List<TrainCar> list) {
        for (TrainCar c : list) {
            if (c.part() == CarPart.LOCO_CAB && c.burn > 0) return true;
            if (c.part() != CarPart.LOCO_CAB && c.part() != CarPart.TENDER) continue;
            for (int i = 0; i < c.getContainerSize(); i++) if (Fuel.isFuel(c.getItem(i))) return true;
        }
        return false;
    }

    /** Turns the train round: the last car leads. Only while standing. */
    void reverse() {
        if (speed > 1.0E-4) return;
        double len = length();
        if (cars.size() > 1) {
            trail = trail.reversed(len, heading);
            Vec3 p0 = trail.at(0, heading), p1 = trail.at(0.3, heading);
            Vec3 h = new Vec3(p0.x - p1.x, 0, p0.z - p1.z);
            heading = h.lengthSqr() > 1.0E-6 ? h.normalize() : heading.reverse();
        } else {
            heading = heading.reverse();
        }
        reversed = !reversed;
    }

    private void keepLoaded(ServerLevel level, List<TrainCar> list, long now) {
        if (now % 20 != 0) return;
        LinkedHashSet<Long> chunks = new LinkedHashSet<>();
        for (TrainCar c : list) chunks.add(ChunkPos.asLong(c.blockPosition()));
        TrainCar leader = list.get(leaderIndex());
        // the track ahead that the train looks at for stations, signals and other trains
        // (far enough to cover the next second of travel, even on fast rails)
        double reach = Math.max(16, speed * 20 * 1.5 + 8);
        for (double d = 8; d < reach + 8; d += 8) {
            Vec3 ahead = leader.position().add(heading.scale(d));
            chunks.add(ChunkPos.asLong(net.minecraft.core.BlockPos.containing(ahead)));
        }
        lastChunks = chunks.stream().mapToLong(Long::longValue).toArray();
        if (!active || !RailSettings.trainsLoadChunks()) return;
        for (long c : lastChunks) level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(c), 2, new ChunkPos(c));
    }

    private void showHud(Player driver, List<TrainCar> list, @Nullable ScheduleEntry entry, boolean held) {
        MutableComponent line = Component.empty();
        if (!name.isEmpty()) line.append(Component.literal(name).withStyle(ChatFormatting.YELLOW)).append("  ");
        line.append(Component.translatable("travelersrailways.train.hud.speed", String.format(Locale.ROOT, "%.1f", speed * 20)));
        if (reversed) line.append("  ").append(Component.translatable("travelersrailways.train.hud.reverse").withStyle(ChatFormatting.GOLD));
        if (held) line.append("  ").append(Component.translatable("travelersrailways.train.hud.held").withStyle(ChatFormatting.RED));
        line.append("  ").append(Component.translatable("travelersrailways.train.hud.steer." + steer.name().toLowerCase(Locale.ROOT)));
        int burn = 0, max = 0;
        boolean steam = false;
        for (TrainCar c : list) if (c.part() == CarPart.LOCO_CAB) {
            steam = true;
            burn += c.burn;
            max += Math.max(1, c.burnMax);
        }
        if (steam) {
            int fuelItems = 0;
            for (TrainCar c : list) if (c.part() == CarPart.TENDER || c.part() == CarPart.LOCO_CAB)
                for (int i = 0; i < c.getContainerSize(); i++) if (Fuel.isFuel(c.getItem(i))) fuelItems += c.getItem(i).getCount();
            line.append("  ").append(Component.translatable("travelersrailways.train.hud.fuel", fuelItems + (burn > 0 ? 1 : 0))
                .withStyle(fuelItems == 0 && burn == 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
        }
        if (!manual && entry != null && !entry.station().isEmpty())
            line.append("  ").append(Component.translatable("travelersrailways.train.hud.next", entry.station()).withStyle(ChatFormatting.AQUA));
        driver.displayClientMessage(line, true);
    }

    // ------------------------------------------------------------------ saving

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        ListTag carList = new ListTag();
        for (int i = 0; i < cars.size(); i++) {
            CompoundTag c = new CompoundTag();
            c.putUUID("car", cars.get(i));
            c.putDouble("offset", offsets.get(i));
            carList.add(c);
        }
        t.put("cars", carList);
        t.putBoolean("reversed", reversed);
        if (!name.isEmpty()) t.putString("name", name);
        t.put("trail", trail.save());
        t.putDouble("hx", heading.x);
        t.putDouble("hz", heading.z);
        t.putDouble("speed", speed);
        t.putBoolean("active", active);
        ListTag chunks = new ListTag();
        for (long c : lastChunks) chunks.add(LongTag.valueOf(c));
        t.put("chunks", chunks);
        return t;
    }

    static Train load(CompoundTag t) {
        Train train = new Train(t.getUUID("id"));
        for (Tag e : t.getList("cars", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            train.cars.add(c.getUUID("car"));
            train.offsets.add(c.getDouble("offset"));
        }
        train.reversed = t.getBoolean("reversed");
        train.name = t.getString("name");
        train.trail = Trail.load(t.getList("trail", Tag.TAG_COMPOUND));
        Vec3 h = new Vec3(t.getDouble("hx"), 0, t.getDouble("hz"));
        if (h.lengthSqr() > 1.0E-6) train.heading = h.normalize();
        train.speed = t.getDouble("speed");
        train.active = t.getBoolean("active");
        ListTag chunks = t.getList("chunks", Tag.TAG_LONG);
        train.lastChunks = new long[chunks.size()];
        for (int i = 0; i < chunks.size(); i++) train.lastChunks[i] = ((LongTag) chunks.get(i)).getAsLong();
        return train;
    }
}
