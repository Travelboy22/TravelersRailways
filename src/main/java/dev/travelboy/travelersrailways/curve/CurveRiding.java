package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Moves minecarts along curve pieces. When any minecart-based vehicle rolls off the end block into a piece, its
 * normal tick is replaced: it slides along the curve by its speed (slopes add or take speed, friction applies,
 * powered pieces push), turns to face along the track, and is handed back to vanilla rail movement at the far end.
 * Riders are carried along as usual. A ride survives saving (kept in the cart's persistent data).
 */
public final class CurveRiding {
    private CurveRiding() {}

    private static final String TAG = "travelersrailways_ride";
    /** How hard a rider's movement keys push a plain cart along a curve (per tick), and up to what speed. */
    private static final double RIDER_PUSH = 0.01, RIDER_TOP_SPEED = 0.15;
    private static final double SLOPE_ACCEL = 0.0078125 / Math.sqrt(0.5); // vanilla slope pull, per unit of rise
    private static final double MIN_SPEED = 0.01;

    /** One cart on one piece: the end it started from, the way it left it, distance travelled and speed. */
    public static final class Ride {
        public final BlockPos from;
        public final EndDir dir;
        public final Connection piece;
        public final CurveGeometry geometry;
        public double s;
        public double speed;
        /** Velocity the mod gave the cart last tick: anything added since (a push) changes the speed. */
        Vec3 lastVelocity = Vec3.ZERO;
        /**
         * The cart's yaw minus the angle of its direction of travel (atan2(z, x)), measured when it reached the
         * curve. Every mod has its own convention (vanilla carts +180, Railcraft locomotives 0, Little Logistics
         * +90); keeping the offset turns the cart the right way round the curve whatever the convention.
         */
        float yawOffset;
        /** For a coupled car: the car of the same train ahead of it, and the gap to keep to it. */
        @Nullable UUID ahead;
        double gap;

        Ride(BlockPos from, Connection piece, double s, double speed) {
            this.from = from;
            this.dir = piece.mine();
            this.piece = piece;
            this.geometry = piece.geometry(from);
            this.s = s;
            this.speed = speed;
        }

        public PieceKey key() {
            return PieceKey.of(from, piece.other());
        }
    }

    /** Identifies a piece independent of which end it is seen from. */
    public record PieceKey(long a, long b) {
        public static PieceKey of(BlockPos x, BlockPos y) {
            long p = x.asLong(), q = y.asLong();
            return p < q ? new PieceKey(p, q) : new PieceKey(q, p);
        }
    }

    private static final Map<UUID, Ride> RIDES = new ConcurrentHashMap<>();
    /** Cars of Traveler's Railways trains that follow their leader along a curve piece (they do not ride it themselves). */
    private static final Map<UUID, PieceKey> FOLLOWERS = new ConcurrentHashMap<>();

    public static void setFollowerPiece(Entity car, @Nullable PieceKey key) {
        if (key == null) FOLLOWERS.remove(car.getUUID());
        else FOLLOWERS.put(car.getUUID(), key);
    }

    @Nullable
    public static Ride ride(Entity e) {
        return RIDES.get(e.getUUID());
    }

    public static boolean riding(Entity e) {
        return RIDES.containsKey(e.getUUID()) || e.getPersistentData().contains(TAG);
    }

    /** The train of a cart riding the given piece (other than {@code exceptTrain}), or null. */
    @Nullable
    public static UUID occupant(PieceKey key, @Nullable UUID exceptTrain, ServerLevel level) {
        for (Map.Entry<UUID, Ride> e : RIDES.entrySet()) {
            if (!e.getValue().key().equals(key)) continue;
            Entity cart = level.getEntity(e.getKey());
            if (!(cart instanceof AbstractMinecart m) || m.isRemoved()) continue;
            UUID id = Trains.trainId(m);
            if (!id.equals(exceptTrain)) return id;
        }
        for (Map.Entry<UUID, PieceKey> e : FOLLOWERS.entrySet()) {
            if (!e.getValue().equals(key)) continue;
            Entity cart = level.getEntity(e.getKey());
            if (!(cart instanceof AbstractMinecart m) || m.isRemoved()) {
                FOLLOWERS.remove(e.getKey());
                continue;
            }
            UUID id = Trains.trainId(m);
            if (!id.equals(exceptTrain)) return id;
        }
        return null;
    }

    public static void clearAll() {
        RIDES.clear();
        FOLLOWERS.clear();
    }

    // ------------------------------------------------------------------ entering

    /** Called every tick a cart is on a curve end block (vanilla rail movement). */
    public static void onEndBlock(ServerLevel level, BlockPos pos, AbstractMinecart cart) {
        if (riding(cart) || Trains.ignored(cart)) return;
        if (!(level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be)) return;
        Vec3 v = cart.getDeltaMovement();
        if (bufferStop(level, pos, be, cart, v)) return;
        double hs = Math.sqrt(v.x * v.x + v.z * v.z);
        var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, pos);
        if (sw != null) {
            onSwitch(level, pos, sw, cart, v, hs);
            return;
        }
        for (Connection c : be.connections()) {
            if (!c.intact()) continue; // a broken-out section: the end of the line
            Direction d = c.mine().cardinal();
            if (d == null) continue;
            double along = v.x * d.getStepX() + v.z * d.getStepZ();
            double offset = (cart.getX() - (pos.getX() + 0.5)) * d.getStepX() + (cart.getZ() - (pos.getZ() + 0.5)) * d.getStepZ();
            // Any motion into the piece counts, however slow: rail movement keeps a cart on the end block's line, but
            // one nudged by others in a crowded train can be moving slowly, or partly sideways, and must not roll off
            // the end onto the ground. A cart standing past the middle, over the piece, is on it too.
            boolean heading = hs > 1.0E-4 && along >= hs * 0.1 && offset >= -0.05;
            if (!heading && offset <= 0.1) continue;
            Ride r = new Ride(pos.immutable(), c, Math.max(0, offset), Math.max(0, along));
            float travelAngle = (float) Math.toDegrees(Math.atan2(d.getStepZ(), d.getStepX()));
            r.yawOffset = facing(cart, cart.getYRot() - travelAngle);
            findAhead(cart, r, new Vec3(d.getStepX(), 0, d.getStepZ()));
            start(cart, r);
            return;
        }
    }

    /**
     * A cart on a switch's rail end block (vanilla rail movement): coming along the trunk it is sent down one of the
     * legs, coming along a leg it goes on along the trunk. Onto a plain rail, rail movement carries it on; onto a
     * curve piece, it starts riding it.
     */
    private static void onSwitch(ServerLevel level, BlockPos pos, dev.travelboy.travelersrailways.rail.Switches.Layout sw,
                                 AbstractMinecart cart, Vec3 v, double hs) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TrackAnchorBlock) || state.getValue(TrackAnchorBlock.DIAGONAL)) return;
        Direction trunk = sw.trunk();
        for (Direction d : new Direction[] {trunk, trunk.getOpposite()}) {
            double along = v.x * d.getStepX() + v.z * d.getStepZ();
            double offset = (cart.getX() - (pos.getX() + 0.5)) * d.getStepX() + (cart.getZ() - (pos.getZ() + 0.5)) * d.getStepZ();
            boolean heading = hs > 1.0E-4 && along >= hs * 0.1 && offset >= -0.05;
            if (!heading && offset <= 0.1) continue;
            // moving towards the trunk: it came along a leg (whichever: from a leg the only way on is the trunk)
            Direction entered = d == trunk ? sw.straight() : trunk;
            java.util.List<Direction> exits = sw.exits(entered);
            if (exits.isEmpty()) return;
            Direction exit = switchExit(level, pos, sw, cart, entered, exits);
            var way = sw.way(exit);
            if (way == null || way.plain()) return; // the plain rails: rail movement carries it on
            Connection c = way.piece();
            Ride r = new Ride(pos.immutable(), c, Math.max(0, offset), Math.max(0, along));
            float travelAngle = (float) Math.toDegrees(Math.atan2(d.getStepZ(), d.getStepX()));
            r.yawOffset = facing(cart, cart.getYRot() - travelAngle);
            findAhead(cart, r, new Vec3(d.getStepX(), 0, d.getStepZ()));
            start(cart, r);
            return;
        }
    }

    private record SwitchChoice(long pos, Direction exit, long tick) {}

    /** The way each cart was sent at the switch it is passing (it must not change while the cart is still on it). */
    private static final Map<UUID, SwitchChoice> SWITCH_CHOICES = new ConcurrentHashMap<>();

    /** Which way a cart arriving along {@code entered} leaves the switch at {@code pos}; shown on its sign, if it has one. */
    private static Direction switchExit(ServerLevel level, BlockPos pos, dev.travelboy.travelersrailways.rail.Switches.Layout sw,
                                        AbstractMinecart cart, Direction entered, java.util.List<Direction> exits) {
        long now = level.getGameTime();
        SwitchChoice before = SWITCH_CHOICES.get(cart.getUUID());
        if (before != null && before.pos() == pos.asLong() && now - before.tick() <= 4 && exits.contains(before.exit())) {
            SWITCH_CHOICES.put(cart.getUUID(), new SwitchChoice(before.pos(), before.exit(), now));
            return before.exit();
        }
        boolean powered = dev.travelboy.travelersrailways.rail.Nodes.powered(level, pos);
        Direction exit;
        if (exits.size() == 1) exit = exits.get(0);
        else if (Trains.ignored(cart)) exit = dev.travelboy.travelersrailways.rail.JunctionRouting.defaultExit(powered, entered, exits);
        else exit = dev.travelboy.travelersrailways.rail.JunctionRouting.decide(level, pos, cart, entered, exits, powered);
        SWITCH_CHOICES.put(cart.getUUID(), new SwitchChoice(pos.asLong(), exit, now));
        if (SWITCH_CHOICES.size() > 512) SWITCH_CHOICES.values().removeIf(c -> now - c.tick() > 40);
        if (entered == sw.trunk() && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            var route = dev.travelboy.travelersrailways.rail.RailGeometry.shapeBetween(sw.trunk(), exit);
            if (route != null) be.setSignRoute(route);
        }
        return exit;
    }

    /**
     * A curve's end block with no track beyond it (no piece that way, no rail in the next block) is the end of the
     * line: a cart rolling out that way stops on it, instead of running off the end onto the ground. True if stopped.
     */
    private static boolean bufferStop(ServerLevel level, BlockPos pos, TrackAnchorBlockEntity be, AbstractMinecart cart, Vec3 v) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TrackAnchorBlock) || state.getValue(TrackAnchorBlock.DIAGONAL)) return false;
        net.minecraft.world.level.block.state.properties.RailShape shape = state.getValue(TrackAnchorBlock.SHAPE);
        for (Direction d : shape == net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH
            ? new Direction[] {Direction.NORTH, Direction.SOUTH} : new Direction[] {Direction.EAST, Direction.WEST}) {
            if (v.x * d.getStepX() + v.z * d.getStepZ() <= 1.0E-4) continue; // not heading that way
            if (be.connection(EndDir.of(d)) != null) continue; // a curve piece goes on that way
            if (dev.travelboy.travelersrailways.rail.RailGeometry.next(level, pos, d, false) != null) continue; // rails go on
            double offset = (cart.getX() - (pos.getX() + 0.5)) * d.getStepX() + (cart.getZ() - (pos.getZ() + 0.5)) * d.getStepZ();
            if (offset < 0) return false; // not yet at the middle: let it roll up to it
            cart.setPos(pos.getX() + 0.5, cart.getY(), pos.getZ() + 0.5);
            cart.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        return false;
    }

    /**
     * The cart's yaw less its direction of travel, as measured, put right: a cart that has only just been put down
     * hasn't been turned along the track yet, and could be measured sideways. Each kind of cart faces its way of
     * travel one way (see {@link CurveVehicles#facingOffset}), front or back: the nearer of those two.
     */
    static float facing(AbstractMinecart cart, float measured) {
        float m = net.minecraft.util.Mth.wrapDegrees(measured), a = CurveVehicles.facingOffset(cart), b = a + 180;
        return net.minecraft.util.Mth.wrapDegrees(Math.abs(net.minecraft.util.Mth.wrapDegrees(m - a)) <= Math.abs(net.minecraft.util.Mth.wrapDegrees(m - b)) ? a : b);
    }

    /**
     * A cart that is on no rail but sitting on a curve's track (pushed off an end block too slowly to be taken on,
     * dropped onto it, left there by an older version): it is put on the curve, rather than left lying on the ground.
     */
    private static void catchOffTrack(ServerLevel level, AbstractMinecart cart) {
        if (Trains.ignored(cart) || cart instanceof dev.travelboy.travelersrailways.stock.TrainCar || cart.isPassenger()) return;
        BlockPos p = cart.blockPosition();
        if (level.getBlockState(p).is(net.minecraft.tags.BlockTags.RAILS) || level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.RAILS)) return;
        CurveSections.Hit h = CurveSections.nearest(level, cart.position(), 0.6, false);
        if (h == null) return;
        Vec3 v = cart.getDeltaMovement();
        Vec3 heading = v.horizontalDistanceSqr() > 1.0E-6 ? v : Vec3.directionFromRotation(0, cart.getYRot());
        attach(level, cart, PieceKey.of(h.owner(), h.other()), heading);
    }

    /** Remembers the nearest car of the same train ahead of this one, and the gap to it. */
    private static void findAhead(AbstractMinecart cart, Ride ride, Vec3 travel) {
        double best = Double.MAX_VALUE;
        for (AbstractMinecart other : Trains.cars(cart)) {
            if (other == cart) continue;
            Vec3 rel = other.position().subtract(cart.position());
            if (rel.dot(travel) <= 0.05) continue; // behind or beside
            double dist = rel.length();
            if (dist < best && dist < 6) {
                best = dist;
                ride.ahead = other.getUUID();
                ride.gap = dist;
            }
        }
    }

    private static void start(AbstractMinecart cart, Ride ride) {
        RIDES.put(cart.getUUID(), ride);
        save(cart, ride);
        place(cart, ride);
    }

    // ------------------------------------------------------------------ riding

    /** Replaces the tick of a riding cart (server side). */
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractMinecart cart) || !(cart.level() instanceof ServerLevel level)) return;
        Ride ride = RIDES.get(cart.getUUID());
        if (ride == null) {
            if (!cart.getPersistentData().contains(TAG)) {
                if (cart.tickCount % 4 == 0) catchOffTrack(level, cart);
                dev.travelboy.travelersrailways.rail.RailcraftSwitches.approach(level, cart);
                return;
            }
            ride = restore(level, cart);
            if (ride == null) {
                cart.getPersistentData().remove(TAG);
                return;
            }
            RIDES.put(cart.getUUID(), ride);
        }
        event.setCanceled(true);
        if (cart.isRemoved()) {
            RIDES.remove(cart.getUUID());
            return;
        }
        step(level, cart, ride);
    }

    private static void step(ServerLevel level, AbstractMinecart cart, Ride ride) {
        CurveGeometry g = ride.geometry;
        Vec3 t = g.tangentAt(ride.s);
        // a furnace minecart runs its own engine below; otherwise it is a plain cart (pushed about, slowing down)
        net.minecraft.world.entity.vehicle.MinecartFurnace furnace = cart instanceof net.minecraft.world.entity.vehicle.MinecartFurnace f ? f : null;
        boolean powered = cart.isPoweredCart() && furnace == null;
        boolean inTrain = Trains.cars(cart).size() > 1;
        bump(level, cart);
        // the leading car of a Traveler's Railways train: its train decides the speed
        Double controlled = dev.travelboy.travelersrailways.stock.TrainRegistry.controlledSpeed(cart);
        if (controlled != null) {
            ride.speed = Math.min(controlled, ride.piece.type().maxSpeed);
        } else {
            // pushes from players, mobs or other carts since last tick count along the track (loose plain carts only:
            // locomotives and coupled cars have other mods' logic touching their velocity, and keep their own speed)
            if (!powered && !inTrain) {
                Vec3 push = cart.getDeltaMovement().subtract(ride.lastVelocity);
                if (push.lengthSqr() > 1.0E-8) ride.speed += push.dot(ride.speed < 0 ? t.scale(-1) : t) * Math.signum(ride.speed == 0 ? 1 : ride.speed);
            }
            // a player riding a plain cart nudges it along with the movement keys, as on ordinary rails: only up to a
            // walking pace, and only along the track
            if (!powered && !inTrain && cart.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player rider
                && (rider.zza != 0 || rider.xxa != 0)) {
                double yaw = Math.toRadians(rider.getYRot());
                Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
                Vec3 wish = forward.scale(rider.zza).add(left.scale(rider.xxa));
                Vec3 flat = new Vec3(t.x, 0, t.z);
                if (wish.lengthSqr() > 1.0E-6 && flat.lengthSqr() > 1.0E-6) {
                    double along = wish.normalize().dot(flat.normalize());
                    boolean slow = Math.abs(ride.speed) < RIDER_TOP_SPEED;
                    if (slow || Math.signum(along) != Math.signum(ride.speed)) ride.speed += RIDER_PUSH * along;
                }
            }
            if (furnace != null && !inTrain) ride.speed = FurnaceCarts.drive(furnace, t, ride.speed);
            // slopes: rising track slows, falling track speeds up (in the direction of travel)
            ride.speed -= SLOPE_ACCEL * t.y * Math.signum(ride.speed == 0 ? 1 : ride.speed);
            var type = ride.piece.type();
            if (type.acceleration != 0) ride.speed += type.acceleration * Math.signum(ride.speed == 0 ? 1 : ride.speed);
            if (!powered && !inTrain && furnace == null) ride.speed *= cart.isVehicle() ? 0.997 : 0.96;
            ride.speed *= type.friction;
            // vanilla rail: 0.4 for plain carts, engines up to 0.6; other kinds of rail cap both at their own top speed
            double max = furnace != null ? Math.min(0.2, type.maxSpeed) : powered ? Math.min(cart.getMaxCartSpeedOnRail(), type == dev.travelboy.travelersrailways.api.RailTypes.RAIL || type == dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL ? 0.6 : type.maxSpeed)
                : type.maxSpeed;
            // a coupled car follows the car ahead of it at the gap it had when it reached the curve
            if (ride.ahead != null && level.getEntity(ride.ahead) instanceof AbstractMinecart lead && !lead.isRemoved()) {
                Ride leadRide = RIDES.get(lead.getUUID());
                double leadSpeed = leadRide != null ? Math.abs(leadRide.speed) : lead.getDeltaMovement().horizontalDistance();
                double dist = lead.position().distanceTo(cart.position());
                ride.speed = Math.max(0, Math.min(max, leadSpeed + 0.25 * (dist - ride.gap)));
                if (dist > ride.gap + 4) ride.ahead = null; // uncoupled or left behind: carry on alone
            }
            if ((powered || inTrain) && ride.ahead == null && ride.speed < 0.05) ride.speed = 0.05; // engines never stall or roll back on a curve
            ride.speed = Math.max(-max, Math.min(max, ride.speed));
            if (!powered && !inTrain && Math.abs(ride.speed) < 0.003) ride.speed = 0;
        }
        keepClear(level, cart, ride);
        double was = ride.s;
        ride.s += ride.speed;
        // a broken-out section ahead is the end of the line: stop short of it (it never moves a cart back)
        double[] open = openRange(level, ride, was);
        if (open != null) {
            if (ride.speed > 0 && ride.s > open[1]) { ride.s = Math.max(was, open[1]); ride.speed = 0; }
            else if (ride.speed < 0 && ride.s < open[0]) { ride.s = Math.min(was, open[0]); ride.speed = 0; }
        }

        if (ride.s >= g.length) {
            leaveFar(level, cart, ride, ride.s - g.length);
            return;
        }
        if (ride.s <= 0 && ride.speed < 0) {
            leaveStart(level, cart, ride, -ride.s);
            return;
        }
        place(cart, ride);
        save(cart, ride);
    }

    /**
     * What a minecart's own tick does about things it runs into, which a cart on a curve doesn't run: carts, players
     * and mobs touching it get pushed and push back (the cart's share of a push is picked up as a push along the
     * track next tick). Cars of the same Traveler's Railways train leave each other alone.
     */
    private static void bump(ServerLevel level, AbstractMinecart cart) {
        var box = cart.getBoundingBox().inflate(0.2, 0, 0.2);
        for (net.minecraft.world.entity.Entity e : level.getEntities(cart, box, net.minecraft.world.entity.EntitySelector.pushableBy(cart))) {
            if (e instanceof AbstractMinecart other && Trains.trainId(other).equals(Trains.trainId(cart))) continue;
            e.push(cart);
        }
    }

    /** Centre to centre, how close a cart on a curve may come to the next cart on the track: carts are a block long. */
    private static final double MIN_GAP = 1.0;

    /**
     * A cart on a curve never runs into or through the cart in front of it on the track (riding the curve or on the
     * rails beyond it): it moves up to a cart length behind it and stops there, and the rest of its speed goes into
     * the cart in front, as when carts meet on ordinary rails. Without this a crowded train pressed together where
     * it left the curve, carts piling into one spot (where a mod like Railcraft blows up crammed carts).
     */
    private static void keepClear(ServerLevel level, AbstractMinecart cart, Ride ride) {
        CurveGeometry g = ride.geometry;
        double speed = Math.abs(ride.speed);
        double way = ride.speed < 0 ? -1 : 1; // a cart standing still looks ahead along the track
        Vec3 here = cart.position();
        Vec3 t = g.tangentAt(ride.s);
        Vec3 dir = new Vec3(t.x, 0, t.z);
        if (dir.lengthSqr() < 1.0E-6) return;
        dir = dir.normalize().scale(way);
        boolean coupled = Trains.cars(cart).size() > 1;
        double allowed = speed;
        AbstractMinecart blocker = null;
        for (AbstractMinecart other : level.getEntitiesOfClass(AbstractMinecart.class, cart.getBoundingBox().inflate(speed + MIN_GAP, 1, speed + MIN_GAP),
            o -> o != cart && o.isAlive())) {
            if (coupled && Trains.trainId(other).equals(Trains.trainId(cart))) continue; // coupled cars keep their own gap
            Vec3 rel = other.position().subtract(here);
            if (Math.abs(rel.y) > 0.9) continue;
            double ahead = rel.x * dir.x + rel.z * dir.z;
            if (ahead <= 0.05) continue; // behind or beside
            double side = Math.abs(rel.x * dir.z - rel.z * dir.x);
            if (side > 0.75) continue; // on another track
            // closer than a cart length already (the cart in front was stopped and put back on its block, say): room
            // is less than nothing, and this cart eases back
            double room = ahead - MIN_GAP;
            if (room < allowed) {
                allowed = room;
                blocker = other;
            }
        }
        if (blocker == null) return;
        // the cart in front takes up the speed this one can't use, along this one's way (a cart on a curve picks a
        // push up along its own track next tick)
        Vec3 bv = blocker.getDeltaMovement();
        double theirs = bv.x * dir.x + bv.z * dir.z;
        if (speed > 0 && theirs < speed) blocker.setDeltaMovement(bv.add(dir.scale(speed - Math.max(0, theirs))));
        if (allowed >= 0) {
            ride.speed = way * allowed;
            return;
        }
        // too close: stand still, a little further back along the track (a step back, not a roll back)
        ride.speed = 0;
        ride.s = Math.max(0, Math.min(g.length, ride.s + way * Math.max(allowed, -0.05)));
    }

    /** Puts the cart on the curve at the ride's distance, facing along the track. */
    private static void place(AbstractMinecart cart, Ride ride) {
        CurveGeometry g = ride.geometry;
        Vec3 p = g.pointAt(ride.s);
        Vec3 t = g.tangentAt(ride.s);
        Vec3 travel = ride.speed < 0 ? t.scale(-1) : t;
        cart.setPos(p.x, p.y, p.z);
        cart.setDeltaMovement(travel.scale(Math.abs(ride.speed)));
        ride.lastVelocity = cart.getDeltaMovement();
        double h = Math.sqrt(t.x * t.x + t.z * t.z);
        // the cart is turned by the track, not by which way it happens to be going: one rolling back (bumped by
        // another, say) doesn't spin round, as on ordinary rails
        float trackAngle = (float) Math.toDegrees(Math.atan2(t.z, t.x));
        cart.setYRot(net.minecraft.util.Mth.wrapDegrees(trackAngle + ride.yawOffset));
        cart.setXRot((float) (Math.atan2(travel.y, h) * 180.0 / Math.PI));
        cart.fallDistance = 0;
        cart.hasImpulse = true;
    }

    private static void leaveFar(ServerLevel level, AbstractMinecart cart, Ride ride, double overshoot) {
        BlockPos end = ride.piece.other();
        EndDir out = ride.piece.theirs().opposite();
        // a piece continuing straight on from the far end: keep riding without touching vanilla movement
        if (carryOn(level, cart, ride, end, out, overshoot, false)) return;
        if (ride.piece.freeTheirs() || out.cardinal() == null) {
            stopAtEnd(cart, ride, ride.geometry.length); // no rail block to go on to: the end of the line
            return;
        }
        finish(cart, CurveGeometry.endPoint(end), out, Math.min(overshoot, 0.45), Math.abs(ride.speed),
            level.getBlockState(end).getBlock() instanceof TrackAnchorBlock);
    }

    private static void leaveStart(ServerLevel level, AbstractMinecart cart, Ride ride, double overshoot) {
        EndDir out = ride.dir.opposite();
        // going backwards through a joint: on to the piece on the other side of it, as going forwards does
        if (carryOn(level, cart, ride, ride.from, out, overshoot, true)) return;
        if (ride.piece.freeMine() || out.cardinal() == null) {
            stopAtEnd(cart, ride, 0);
            return;
        }
        finish(cart, CurveGeometry.endPoint(ride.from), out, Math.min(overshoot, 0.45), Math.abs(ride.speed), true);
    }

    /** Rides on from end block {@code end} onto the unbroken piece leaving it in {@code out}, if there is one. */
    private static boolean carryOn(ServerLevel level, AbstractMinecart cart, Ride ride, BlockPos end, EndDir out, double overshoot, boolean backwards) {
        if (!(level.getBlockEntity(end) instanceof TrackAnchorBlockEntity be)) return false;
        Connection next;
        var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, end);
        if (sw != null) {
            // a switch: the way it sends the cart (onto a plain rail: rail movement takes over, see finish)
            Direction entered = sw.labelTo(backwards ? ride.piece.other() : ride.from);
            if (entered == null) return false;
            java.util.List<Direction> exits = sw.exits(entered);
            if (exits.isEmpty()) return false;
            var way = sw.way(switchExit(level, end, sw, cart, entered, exits));
            if (way == null || way.plain()) return false;
            next = way.piece();
        } else {
            next = be.connection(out);
        }
        if (next == null || !next.intact()) return false;
        Ride r = new Ride(end, next, Math.min(overshoot, 0.5), Math.abs(ride.speed));
        // the cart keeps facing the same way: going backwards, the next piece runs the other way to this one
        r.yawOffset = backwards ? net.minecraft.util.Mth.wrapDegrees(ride.yawOffset + 180) : ride.yawOffset;
        r.ahead = ride.ahead;
        r.gap = ride.gap;
        RIDES.put(cart.getUUID(), r);
        place(cart, r);
        save(cart, r);
        return true;
    }

    /** The track ends here with nothing to roll on to (no rail block): the cart stops on the end of the piece. */
    private static void stopAtEnd(AbstractMinecart cart, Ride ride, double s) {
        ride.s = s;
        ride.speed = 0;
        place(cart, ride);
        save(cart, ride);
    }

    /** Back to vanilla rail movement on the end block, heading {@code out}. */
    private static void finish(AbstractMinecart cart, Vec3 c, EndDir out, double offset, double speed, boolean onRail) {
        RIDES.remove(cart.getUUID());
        cart.getPersistentData().remove(TAG);
        Vec3 d = out.vec();
        cart.setPos(c.x + d.x * offset, c.y, c.z + d.z * offset);
        cart.setDeltaMovement(d.scale(speed));

    }

    // ------------------------------------------------------------------ saving

    private static void save(AbstractMinecart cart, Ride ride) {
        CompoundTag t = new CompoundTag();
        t.putLong("from", ride.from.asLong());
        t.putString("dir", ride.dir.name());
        t.putDouble("s", ride.s);
        t.putDouble("speed", ride.speed);
        t.putFloat("yawOffset", ride.yawOffset);
        t.putLong("other", ride.piece.other().asLong());
        cart.getPersistentData().put(TAG, t);
    }

    @Nullable
    private static Ride restore(ServerLevel level, AbstractMinecart cart) {
        CompoundTag t = cart.getPersistentData().getCompound(TAG);
        BlockPos from = BlockPos.of(t.getLong("from"));
        EndDir dir = EndDir.byName(t.getString("dir"));
        if (dir == null || !level.isLoaded(from) || !(level.getBlockEntity(from) instanceof TrackAnchorBlockEntity be)) return null;
        // (a piece with a gap: the cart stays on, short of it); at a switch two pieces leave the same way: the one it was on
        Connection c = t.contains("other") ? be.connectionTo(BlockPos.of(t.getLong("other"))) : be.anyConnection(dir);
        if (c == null) return null;
        Ride r = new Ride(from, c, t.getDouble("s"), t.getDouble("speed"));
        r.yawOffset = facing(cart, t.getFloat("yawOffset")); // (carts put down sideways by 1.6.17 straighten out)
        return r;
    }

    // ------------------------------------------------------------------ handing a ride to another car

    /**
     * Puts a car that stands on a curve piece (but is not riding it) onto the piece, heading along {@code heading}.
     * Used when a train turns round on a curve: its car at the other end becomes the leader and must ride the piece
     * itself, or it would stand off the rails and the train could never move again.
     */
    public static boolean attach(ServerLevel level, AbstractMinecart cart, PieceKey key, Vec3 heading) {
        BlockPos a = BlockPos.of(key.a()), b = BlockPos.of(key.b());
        if (!(level.getBlockEntity(a) instanceof TrackAnchorBlockEntity ea) || !(level.getBlockEntity(b) instanceof TrackAnchorBlockEntity eb)) return false;
        Connection fromA = ea.connectionTo(b), fromB = eb.connectionTo(a);
        if (fromA == null || fromB == null || !fromA.intact()) return false;
        CurveGeometry g = fromA.geometry(a);
        // the point of the piece nearest the car
        double bestS = 0, bestD = Double.MAX_VALUE;
        for (double s = 0; s <= g.length; s += 0.05) {
            double d = g.pointAt(s).distanceToSqr(cart.position());
            if (d < bestD) { bestD = d; bestS = s; }
        }
        if (bestD > 1.5 * 1.5) return false;
        // over the rail block at a straight end, ordinary rail movement carries the car (and a car that has just
        // left the piece must not be put back on it)
        if (bestS < 0.5 && fromA.mine().cardinal() != null) return false;
        if (bestS > g.length - 0.5 && fromA.theirs().cardinal() != null) return false;
        Vec3 t = g.tangentAt(bestS);
        boolean forward = t.x * heading.x + t.z * heading.z >= 0;
        Ride r = forward ? new Ride(a, fromA, bestS, 0) : new Ride(b, fromB, g.length - bestS, 0);
        Vec3 travel = forward ? t : t.scale(-1);
        r.yawOffset = facing(cart, cart.getYRot() - (float) Math.toDegrees(Math.atan2(travel.z, travel.x)));
        RIDES.put(cart.getUUID(), r);
        save(cart, r);
        return true;
    }

    /** Takes a car off the piece it rides, leaving it where it is (it no longer leads its train). */
    public static void drop(Entity cart) {
        RIDES.remove(cart.getUUID());
        cart.getPersistentData().remove(TAG);
    }

    /**
     * The track of a piece is going (broken, or its end block removed): every train on it breaks where it is, so
     * nothing is left hanging in the air. A Traveler's Railways train breaks whole (see
     * {@link dev.travelboy.travelersrailways.stock.TrainAssembly#wreck}); any other cart breaks as if hit hard.
     */
    public static void wreckTrains(ServerLevel level, PieceKey key) {
        java.util.Set<UUID> carts = new java.util.HashSet<>();
        for (Map.Entry<UUID, Ride> e : RIDES.entrySet()) if (e.getValue().key().equals(key)) carts.add(e.getKey());
        for (Map.Entry<UUID, PieceKey> e : FOLLOWERS.entrySet()) if (e.getValue().equals(key)) carts.add(e.getKey());
        for (UUID id : carts) {
            RIDES.remove(id);
            FOLLOWERS.remove(id);
            if (!(level.getEntity(id) instanceof AbstractMinecart cart) || cart.isRemoved()) continue;
            cart.getPersistentData().remove(TAG);
            if (cart instanceof dev.travelboy.travelersrailways.stock.TrainCar car) dev.travelboy.travelersrailways.stock.TrainAssembly.wreck(level, car);
            else cart.hurt(cart.damageSources().generic(), 1000f);
        }
    }

    /** Half a cart's length: a cart this close to a gap (centre to edge) is over it. */
    private static final double HALF_CART = 0.5;

    /**
     * One section of a piece is being broken out: only the trains on that section break. Carts elsewhere on the
     * piece stay on it, and stop at the gap (see {@link #openRange}).
     */
    public static void wreckSection(ServerLevel level, BlockPos owner, Connection fromOwner, int section) {
        double[] r = Curves.sectionRange(owner, fromOwner, section);
        double lo = r[0] - HALF_CART + 0.05, hi = r[1] + HALF_CART - 0.05;
        CurveGeometry g = fromOwner.geometry(owner);
        PieceKey key = PieceKey.of(owner, fromOwner.other());
        java.util.Set<UUID> hit = new java.util.HashSet<>();
        for (Map.Entry<UUID, Ride> e : RIDES.entrySet()) {
            Ride ride = e.getValue();
            if (!ride.key().equals(key)) continue;
            double s = ride.from.equals(owner) ? ride.s : g.length - ride.s;
            if (s >= lo && s <= hi) hit.add(e.getKey());
        }
        for (Map.Entry<UUID, PieceKey> e : FOLLOWERS.entrySet()) {
            if (!e.getValue().equals(key) || !(level.getEntity(e.getKey()) instanceof AbstractMinecart cart)) continue;
            double bestS = 0, bestD = Double.MAX_VALUE;
            for (double s = 0; s <= g.length; s += 0.05) {
                double d = g.pointAt(s).distanceToSqr(cart.position());
                if (d < bestD) { bestD = d; bestS = s; }
            }
            if (bestS >= lo && bestS <= hi) hit.add(e.getKey());
        }
        for (UUID id : hit) {
            RIDES.remove(id);
            FOLLOWERS.remove(id);
            if (!(level.getEntity(id) instanceof AbstractMinecart cart) || cart.isRemoved()) continue;
            cart.getPersistentData().remove(TAG);
            if (cart instanceof dev.travelboy.travelersrailways.stock.TrainCar car) dev.travelboy.travelersrailways.stock.TrainAssembly.wreck(level, car);
            else cart.hurt(cart.damageSources().generic(), 1000f);
        }
    }

    /**
     * The stretch of its piece a cart may ride, as distances along its ride: the whole piece, or, where sections are
     * broken out, up to half a cart short of the gaps either side of it. Null if the piece has no gaps.
     */
    @Nullable
    private static double[] openRange(ServerLevel level, Ride ride, double here) {
        if (!(level.getBlockEntity(ride.from) instanceof TrackAnchorBlockEntity be)) return null;
        Connection live = be.connectionTo(ride.piece.other());
        if (live == null || live.gaps().isEmpty() || !live.other().equals(ride.piece.other())) return null;
        BlockPos owner = Curves.owner(ride.from, live);
        boolean flip = !owner.equals(ride.from);
        Connection fromOwner = !flip ? live : level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity o ? o.connectionTo(ride.from) : null;
        if (fromOwner == null) return null;
        double len = ride.geometry.length, lo = 0, hi = len;
        int n = Curves.segments(fromOwner, owner);
        for (int gap : fromOwner.gaps()) {
            if (gap < 0 || gap >= n) continue;
            double[] r = Curves.sectionRange(owner, fromOwner, gap);
            double a = flip ? len - r[1] : r[0], b = flip ? len - r[0] : r[1];
            if (b <= here) lo = Math.max(lo, b + HALF_CART);
            else if (a >= here) hi = Math.min(hi, a - HALF_CART);
        }
        return new double[] {lo, hi};
    }

    /** A piece was removed: carts on it drop off where they are. */
    public static void pieceRemoved(PieceKey key) {
        RIDES.entrySet().removeIf(e -> e.getValue().key().equals(key));
    }
}
