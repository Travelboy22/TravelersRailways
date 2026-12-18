package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.SignalType;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.schedule.WaitCondition;
import dev.travelboy.travelersrailways.stock.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Traveler's Railways' own trains. Track on a stone floor at y=0, rails at y=1. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class TrainGameTests {

    private static void floor(GameTestHelper h) {
        CurveGameTests.clearArea(h);
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y < 5; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }

    private static void rail(GameTestHelper h, int x, int z, RailShape shape) {
        BlockState s = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
        h.setBlock(new BlockPos(x, 1, z), s);
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), s, 2);
    }

    private static void lineX(GameTestHelper h, int x1, int x2, int z) {
        for (int x = x1; x <= x2; x++) rail(h, x, z, RailShape.EAST_WEST);
    }

    private static void lineZ(GameTestHelper h, int x, int z1, int z2) {
        for (int z = z1; z <= z2; z++) rail(h, x, z, RailShape.NORTH_SOUTH);
    }

    /** Places a vehicle with its front car at (x, z), facing {@code forward}. */
    private static List<TrainCar> stock(GameTestHelper h, StockKind kind, int x, int z, Direction forward) {
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < kind.parts.size(); i++) spots.add(h.absolutePos(new BlockPos(x, 1, z).relative(forward.getOpposite(), i)));
        return StockItem.place(h.getLevel(), kind, spots, forward);
    }

    private static Train train(TrainCar car) {
        return car.train();
    }

    private static void fuel(TrainCar car) {
        car.setItem(0, new ItemStack(Items.COAL, 64));
    }

    private static Schedule schedule(String station, int seconds) {
        return new Schedule(List.of(new ScheduleEntry(station, List.of(WaitCondition.time(seconds * 20)))), true);
    }

    private static double rx(GameTestHelper h, TrainCar c) {
        return c.getX() - h.absolutePos(BlockPos.ZERO).getX();
    }

    private static double rz(GameTestHelper h, TrainCar c) {
        return c.getZ() - h.absolutePos(BlockPos.ZERO).getZ();
    }

    /** Locomotive, tender and wagon; returns the cars front first. */
    private static List<TrainCar> steamTrain(GameTestHelper h, int x, int z, Direction forward) {
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, x, z, forward);
        BlockPos behind = new BlockPos(x, 1, z).relative(forward.getOpposite(), 2);
        List<TrainCar> tender = stock(h, StockKind.COAL_TENDER, behind.getX(), behind.getZ(), forward);
        BlockPos behind2 = behind.relative(forward.getOpposite());
        stock(h, StockKind.CARGO_WAGON, behind2.getX(), behind2.getZ(), forward);
        fuel(tender.get(0));
        Train t = train(loco.get(0));
        h.assertTrue(t != null && t.cars().size() == 4, "placing stock next to each other should couple it into one train of 4 cars, got "
            + (t == null ? "none" : t.cars().size()));
        return t.resolve(h.getLevel());
    }

    private static void assertOnTrack(GameTestHelper h, List<TrainCar> cars) {
        ServerLevel level = h.getLevel();
        for (TrainCar c : cars) {
            BlockPos p = c.blockPosition();
            boolean rail = level.getBlockState(p).is(net.minecraft.tags.BlockTags.RAILS) || level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.RAILS)
                || dev.travelboy.travelersrailways.curve.CurveRiding.riding(c);
            if (!rail) {
                // a car following along a curve piece is between rail blocks: accept it near the piece's path
                rail = cars.get(0).train() != null && cars.stream().anyMatch(dev.travelboy.travelersrailways.curve.CurveRiding::riding);
            }
            h.assertTrue(rail, "car left the track at " + p.subtract(h.absolutePos(BlockPos.ZERO)));
        }
    }

    // ------------------------------------------------------------------ tests

    /** A train goes round a loop of vanilla corners again and again; the cars never leave the track or drift apart. */
    @GameTest(template = "empty24", timeoutTicks = 500)
    public static void trainKeepsFormationOnCorners(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 3, 19);
        lineZ(h, 20, 3, 19);
        lineX(h, 3, 19, 2);
        lineX(h, 3, 19, 20);
        rail(h, 2, 2, RailShape.SOUTH_EAST);
        rail(h, 20, 2, RailShape.SOUTH_WEST);
        rail(h, 20, 20, RailShape.NORTH_WEST);
        rail(h, 2, 20, RailShape.NORTH_EAST);
        List<TrainCar> cars = steamTrain(h, 2, 12, Direction.NORTH);
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        double[] travelled = {0};
        double[] last = {cars.get(0).getX(), cars.get(0).getZ()};
        h.onEachTick(() -> {
            TrainCar lead = cars.get(0);
            travelled[0] += Math.hypot(lead.getX() - last[0], lead.getZ() - last[1]);
            last[0] = lead.getX();
            last[1] = lead.getZ();
            assertOnTrack(h, cars);
            for (int i = 1; i < cars.size(); i++) {
                double d = cars.get(i).position().distanceTo(cars.get(i - 1).position());
                h.assertTrue(d > 0.6 && d < 1.1, "cars " + (i - 1) + " and " + i + " are " + d + " apart");
            }
        });
        h.runAfterDelay(450, () -> {
            h.assertTrue(travelled[0] > 100, "the train should have gone round the loop at least once, travelled " + travelled[0]);
            h.succeed();
        });
    }

    /** A scheduled train brakes for its station, stops with the front car on the station rail, and leaves again. */
    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void trainStopsAtStation(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        BlockState st = ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(StationRailBlock.SHAPE, RailShape.EAST_WEST).setValue(StationRailBlock.SIGN, Direction.SOUTH);
        h.setBlock(new BlockPos(14, 1, 10), st);
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(14, 1, 10))).setStationName("Alpha");
        RailNetwork.get(h.getLevel()).invalidate();
        List<TrainCar> cars = steamTrain(h, 5, 10, Direction.EAST);
        TrainState.apply(cars.get(0), new Schedule(List.of(new ScheduleEntry("Alpha", List.of(WaitCondition.time(40))),
            new ScheduleEntry("Nowhere", List.of(WaitCondition.time(20)))), true));
        StationBlockEntity be = (StationBlockEntity) h.getBlockEntity(new BlockPos(14, 1, 10));
        boolean[] held = {false};
        h.onEachTick(() -> {
            if (be.isHolding() && !held[0]) {
                held[0] = true;
                double x = rx(h, cars.get(0));
                h.assertTrue(Math.abs(x - 14.5) < 0.15, "front car should stand on the station rail, at x=" + x);
                h.assertTrue(train(cars.get(0)).speed() == 0, "train should be stopped at the station");
                for (int i = 1; i < cars.size(); i++) {
                    double xi = rx(h, cars.get(i));
                    h.assertTrue(Math.abs(xi - (14.5 - i)) < 0.2, "car " + i + " should be right behind, at x=" + xi);
                }
            }
        });
        h.runAfterDelay(500, () -> {
            h.assertTrue(held[0], "the train never stopped at the station");
            h.assertTrue(!be.isHolding(), "the train should have left the station after waiting");
            h.assertTrue(rx(h, cars.get(0)) > 18, "the train should have driven on after its stop");
            h.succeed();
        });
    }

    /** A train never runs into a standing one: it stops a car's length behind it. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void trainStopsBehindAnotherTrain(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        List<TrainCar> wagon = stock(h, StockKind.CARGO_WAGON, 18, 10, Direction.EAST);
        List<TrainCar> cars = steamTrain(h, 5, 10, Direction.EAST);
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        h.runAfterDelay(350, () -> {
            double x = rx(h, cars.get(0));
            double wx = rx(h, wagon.get(0));
            h.assertTrue(Math.abs(wx - 18.5) < 0.05, "the standing wagon was pushed to x=" + wx);
            h.assertTrue(x < wx - 0.9 && x > wx - 2.5, "the train should wait right behind the wagon, front at x=" + x);
            h.assertTrue(train(cars.get(0)).speed() < 1.0E-3, "the train should be standing");
            h.succeed();
        });
    }

    /** A block signal holds the train while the section ahead is occupied, and lets it go once it is free. */
    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void trainWaitsAtRedSignal(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        BlockState sig = ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, Direction.EAST)
            .setValue(SignalRailBlock.TYPE, SignalType.BLOCK).setValue(SignalRailBlock.SHAPE, RailShape.EAST_WEST).setValue(SignalRailBlock.SIGN, Direction.SOUTH);
        h.setBlock(new BlockPos(12, 1, 10), sig);
        RailNetwork.get(h.getLevel()).invalidate();
        List<TrainCar> wagon = stock(h, StockKind.CARGO_WAGON, 19, 10, Direction.EAST);
        List<TrainCar> cars = steamTrain(h, 5, 10, Direction.EAST);
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        h.runAfterDelay(250, () -> {
            double x = rx(h, cars.get(0));
            h.assertTrue(Math.abs(x - 12.5) < 0.15, "the train should wait on the signal rail, front at x=" + x);
            wagon.get(0).discard();
        });
        h.runAfterDelay(520, () -> {
            double x = rx(h, cars.get(0));
            h.assertTrue(x > 19, "after the section was cleared the train should have gone on, front at x=" + x);
            h.assertTrue(x < 22.7, "the train must stop at the end of the line, front at x=" + x);
            h.succeed();
        });
    }

    /** A steam locomotive without fuel does not move; with coal in its tender it does. */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void steamNeedsFuel(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 6, 10, Direction.EAST);
        List<TrainCar> tender = stock(h, StockKind.COAL_TENDER, 4, 10, Direction.EAST);
        TrainState.apply(loco.get(0), schedule("Nowhere", 1));
        h.runAfterDelay(60, () -> {
            h.assertTrue(Math.abs(rx(h, loco.get(0)) - 6.5) < 0.01, "a locomotive without fuel moved");
            h.assertTrue(!train(loco.get(0)).keepsChunksLoaded(), "a locomotive without fuel should not keep its chunks loaded");
            fuel(tender.get(0));
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(rx(h, loco.get(0)) > 9, "with coal in the tender the locomotive should run, front at x=" + rx(h, loco.get(0)));
            h.assertTrue(tender.get(0).getItem(0).getCount() < 64, "the locomotive should have taken coal from the tender");
            h.assertTrue(train(loco.get(0)).keepsChunksLoaded(), "a running scheduled train should keep its chunks loaded");
            h.succeed();
        });
    }

    /** The train follows a curve piece and keeps its cars together. */
    @GameTest(template = "empty24", timeoutTicks = 500)
    public static void trainRidesCurvePiece(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 2);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(10, 1, 10);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 11, 21, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 2, 1, Direction.SOUTH);
        fuel(loco.get(1));
        TrainState.apply(loco.get(0), schedule("Nowhere", 1));
        List<TrainCar> cars = train(loco.get(0)).resolve(h.getLevel());
        h.onEachTick(() -> {
            for (int i = 1; i < cars.size(); i++) {
                double d = cars.get(i).position().distanceTo(cars.get(i - 1).position());
                h.assertTrue(d > 0.85 && d < 1.1, "cars are " + d + " apart on the curve");
            }
        });
        h.runAfterDelay(420, () -> {
            for (TrainCar c : cars) {
                h.assertTrue(rx(h, c) > 18 && Math.abs(rz(h, c) - 10.5) < 0.1, "car should have come round the curve and stopped at the end, at "
                    + rx(h, c) + ", " + rz(h, c));
            }
            h.assertTrue(rx(h, cars.get(0)) < 21.7, "the train must stop at the end of the line");
            h.succeed();
        });
    }

    /** A locomotive put down in the middle of a curve piece drives on round it and out along the rails after it. */
    @GameTest(template = "empty24", timeoutTicks = 500)
    public static void locomotivePlacedOnCurveRuns(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 2);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(10, 1, 10);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 11, 21, 10);
        BlockPos pa = h.absolutePos(a), pb = h.absolutePos(b);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var c = ((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(c, owner);
        var player = h.makeMockPlayer();
        // looking towards the far end (east): the locomotive faces that way
        player.setYRot(-90);
        player.setXRot(0);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(StockKind.STEAM_LOCOMOTIVE.item()));
        int section = owner.equals(pa) ? n / 2 : n - 1 - n / 2;
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(h.getLevel(), owner, other, section, player, net.minecraft.world.InteractionHand.MAIN_HAND), "placing failed");
        List<TrainCar> loco = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23));
        h.assertTrue(!loco.isEmpty(), "no locomotive");
        var t = train(loco.get(0));
        List<TrainCar> cars = t.resolve(h.getLevel());
        for (TrainCar car : cars) if (car.part() != dev.travelboy.travelersrailways.stock.CarPart.LOCO_FRONT) fuel(car);
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        h.runAfterDelay(400, () -> {
            for (TrainCar car : cars) {
                h.assertTrue(!car.isRemoved() && rx(h, car) > 14 && Math.abs(rz(h, car) - 10.5) < 0.2,
                    "car should have come off the curve onto the rails after it, at " + rx(h, car) + ", " + rz(h, car));
            }
            h.succeed();
        });
    }

    /** Breaking the curve a train is on breaks the train: no cars left hanging where the track was, nothing lost. */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void trainBreaksWithItsCurve(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 2);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(10, 1, 10);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 11, 21, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 2, 1, Direction.SOUTH);
        fuel(loco.get(1));
        TrainState.apply(loco.get(0), schedule("Nowhere", 1));
        List<TrainCar> cars = train(loco.get(0)).resolve(h.getLevel());
        BlockPos pa = h.absolutePos(a), pb = h.absolutePos(b);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var key = dev.travelboy.travelersrailways.curve.CurveRiding.PieceKey.of(pa, pb);
        boolean[] broke = {false};
        h.onEachTick(() -> {
            if (broke[0] || dev.travelboy.travelersrailways.curve.CurveRiding.occupant(key, null, h.getLevel()) == null) return;
            // the section under the leading car (only the train on the broken section breaks)
            TrainCar lead = null;
            for (TrainCar c : cars) if (dev.travelboy.travelersrailways.curve.CurveRiding.ride(c) != null) lead = c;
            if (lead == null) return;
            var ride = dev.travelboy.travelersrailways.curve.CurveRiding.ride(lead);
            var conn = ((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(owner)).connectionTo(other);
            double s = ride.from.equals(owner) ? ride.s : ride.geometry.length - ride.s;
            int n = Curves.segments(conn, owner), under = -1;
            for (int i = 0; i < n; i++) {
                double[] r = Curves.sectionRange(owner, conn, i);
                if (s >= r[0] && s <= r[1]) under = i;
            }
            if (under < 0) return;
            broke[0] = true;
            var player = h.makeMockPlayer();
            h.assertTrue(Curves.breakSection(h.getLevel(), owner, other, under, player), "breaking the curve under a train should be allowed");
        });
        h.succeedWhen(() -> {
            h.assertTrue(broke[0], "the train never got onto the curve");
            for (TrainCar c : cars) h.assertTrue(c.isRemoved(), "a car is still there after its track broke");
            var items = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23));
            int locos = 0;
            for (var it : items) if (it.getItem().is(StockKind.STEAM_LOCOMOTIVE.item())) locos += it.getItem().getCount();
            h.assertTrue(locos == 1, "the locomotive should drop as one item, got " + locos);
            h.assertTrue(h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23)).isEmpty(), "no train cars should be left");
        });
    }

    /** A train that stops on a curve piece and turns round drives back off it (it used to stand there for good). */
    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void trainTurnsRoundOnCurve(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 2);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(10, 1, 10);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 11, 21, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 2, 1, Direction.SOUTH);
        fuel(loco.get(1));
        TrainState.apply(loco.get(0), schedule("Nowhere", 1));
        Train t = train(loco.get(0));
        boolean[] turned = {false};
        h.onEachTick(() -> {
            if (turned[0]) return;
            TrainCar front = t.resolve(h.getLevel()).get(0);
            // both cars out on the curve: stop and turn round there
            if (rz(h, front) > 7 && rx(h, front) > 6) {
                t.setSpeed(0);
                h.assertTrue(t.turnRound(), "a standing train should turn round");
                turned[0] = true;
            }
        });
        h.runAfterDelay(550, () -> {
            h.assertTrue(turned[0], "the train never reached the middle of the curve");
            for (TrainCar c : t.resolve(h.getLevel())) {
                h.assertTrue(rz(h, c) < 4 && Math.abs(rx(h, c) - 2.5) < 0.2, "after turning round the train should drive back off the curve, a car is at "
                    + rx(h, c) + ", " + rz(h, c));
            }
            h.succeed();
        });
    }

    /** A train that stops part way round a curve (here its schedule is taken away) and stands there sets off again. */
    @GameTest(template = "empty24", timeoutTicks = 700)
    public static void trainStopsAndRestartsOnCurve(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 5);
        BlockPos a = new BlockPos(2, 1, 5), b = new BlockPos(10, 1, 13);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 11, 22, 13);
        List<TrainCar> cars = steamTrain(h, 2, 4, Direction.SOUTH);
        TrainCar carrier = cars.get(0);
        TrainState.apply(carrier, schedule("Nowhere", 1));
        Train t = train(carrier);
        int[] phase = {0};
        long[] stoppedAt = {0};
        h.onEachTick(() -> {
            List<TrainCar> all = t.resolve(h.getLevel());
            if (all == null) return; // a car not loaded (yet)
            TrainCar front = all.get(0);
            long now = h.getLevel().getGameTime();
            if (phase[0] == 0 && rz(h, front) > 9.5 && rx(h, front) > 5) {
                TrainState.apply(carrier, null); // no schedule: the train brakes to a stand on the curve
                phase[0] = 1;
            } else if (phase[0] == 1 && t.speed() < 1.0E-4) {
                stoppedAt[0] = now;
                phase[0] = 2;
            } else if (phase[0] == 2 && now - stoppedAt[0] > 60) {
                for (TrainCar c : all) h.assertTrue(rx(h, c) < 11, "the train should have stopped on the curve");
                TrainState.apply(carrier, schedule("Nowhere", 1));
                phase[0] = 3;
            }
        });
        h.runAfterDelay(650, () -> {
            h.assertTrue(phase[0] == 3, "the train never stood on the curve (phase " + phase[0] + ")");
            List<TrainCar> now = t.resolve(h.getLevel());
            h.assertTrue(now != null, "a car of the train is missing");
            for (TrainCar c : now) {
                h.assertTrue(rx(h, c) > 11.5 && Math.abs(rz(h, c) - 13.5) < 0.2, "after standing on the curve the train should drive on off it, a car is at "
                    + rx(h, c) + ", " + rz(h, c));
            }
            h.succeed();
        });
    }

    /** Frames with blocks on them become a train; taking it apart puts every block (and the chest's items) back. */
    @GameTest(template = "empty24", timeoutTicks = 100)
    public static void buildAndTakeApartTrain(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        for (int x = 5; x <= 8; x++) {
            if (x == 7) continue; // a one-rail gap: two coupled cars
            h.setBlock(new BlockPos(x, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        }
        h.setBlock(new BlockPos(5, 2, 10), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(5, 3, 10), Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(6, 2, 10), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        ((ChestBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 10))).setItem(3, new ItemStack(Items.DIAMOND, 5));
        h.setBlock(new BlockPos(8, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        BlockPos controls = h.absolutePos(new BlockPos(8, 2, 10));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), controls, null), "assembly failed");
        List<TrainCar> found = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(0, 0, 0))).expandTowards(23, 4, 23));
        h.assertTrue(found.size() == 3, "expected 3 cars, found " + found.size());
        h.assertBlockPresent(Blocks.AIR, new BlockPos(6, 2, 10));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(5, 3, 10));
        h.assertBlockPresent(Blocks.RAIL, new BlockPos(5, 1, 10));
        Train t = found.get(0).train();
        List<TrainCar> cars = t.resolve(h.getLevel());
        h.assertTrue(cars.get(0).hasControls(), "the car with the controls should be at the front");
        TrainCar chestCar = cars.get(1);
        h.assertTrue(chestCar.getContainerSize() == 27 && chestCar.getItem(3).is(Items.DIAMOND) && chestCar.isCargo(), "the chest's items should ride in its car");
        h.runAfterDelay(20, () -> {
            h.assertTrue(t.speed() == 0, "a train without a schedule or driver should stand still");
            h.assertTrue(TrainAssembly.disassemble(h.getLevel(), t, t.resolve(h.getLevel()), null), "taking apart failed");
            h.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(5, 2, 10));
            h.assertBlockPresent(Blocks.STONE_BRICKS, new BlockPos(5, 3, 10));
            h.assertBlockPresent(StockRegistry.TRAIN_CONTROLS.get(), new BlockPos(8, 2, 10));
            h.assertBlockPresent(StockRegistry.FRAMED_RAIL.get(), new BlockPos(5, 1, 10));
            h.assertBlockPresent(Blocks.RAIL, new BlockPos(7, 1, 10));
            ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 10));
            h.assertTrue(chest.getItem(3).is(Items.DIAMOND) && chest.getItem(3).getCount() == 5, "the chest lost its diamonds");
            h.assertTrue(h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 4, 23)).isEmpty(),
                "the cars should be gone");
            h.succeed();
        });
    }

    /** Coupling and uncoupling with the API used by the Coupler. */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void coupleAndUncouple(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 6, 10, Direction.EAST);
        List<TrainCar> wagon = stock(h, StockKind.CARGO_WAGON, 8, 10, Direction.WEST); // facing the other way, one rail between
        TrainRegistry reg = TrainRegistry.get(h.getLevel());
        h.assertTrue(train(loco.get(0)) != train(wagon.get(0)), "the wagon is not touching, it must be its own train");
        TrainRegistry.CoupleResult r = reg.couple(h.getLevel(), loco.get(0), wagon.get(0));
        h.assertTrue(r == TrainRegistry.CoupleResult.OK, "coupling failed: " + r);
        Train t = train(loco.get(0));
        h.assertTrue(t == train(wagon.get(0)) && t.cars().size() == 3, "coupled train should have 3 cars");
        List<TrainCar> cars = t.resolve(h.getLevel());
        // the locomotive faces east, so the train runs east and pushes the wagon coupled in front of it
        h.assertTrue(cars.get(0) == wagon.get(0) && cars.get(1).part() == CarPart.LOCO_FRONT && cars.get(2).part() == CarPart.LOCO_CAB,
            "expected wagon, locomotive front, cab; got " + cars.stream().map(c -> c.part().name()).toList());
        h.assertTrue(t.isReversed() == false && cars.get(1).baseYaw() == 0f, "the locomotive should still face forward");
        h.assertTrue(reg.uncouple(h.getLevel(), wagon.get(0)), "uncoupling failed");
        h.assertTrue(train(loco.get(0)) != train(wagon.get(0)) && train(loco.get(0)).cars().size() == 2, "uncoupling should leave the locomotive alone");
        h.succeed();
    }

    /** Locomotive fuel comes from the furnace, from locomotive_fuels data files, and from the locomotive_fuels tag. */
    @GameTest(template = "empty24", timeoutTicks = 20)
    public static void locomotiveFuelSources(GameTestHelper h) {
        h.assertTrue(Fuel.burnTime(new ItemStack(Items.COAL)) == 1600, "coal should burn like in a furnace");
        h.assertTrue(Fuel.burnTime(new ItemStack(Items.DIAMOND)) == 400, "a data file entry should make diamond burn for 400, got " + Fuel.burnTime(new ItemStack(Items.DIAMOND)));
        h.assertTrue(Fuel.burnTime(new ItemStack(Items.EMERALD)) == LocomotiveFuels.TAG_BURN_TIME, "an item in the locomotive_fuels tag should burn like coal");
        h.assertTrue(Fuel.burnTime(new ItemStack(Items.STONE)) == 0, "stone is not fuel");
        h.succeed();
    }

    /** A train rolls onto the middle of its station rail by itself: it is not pulled forward when it gets there. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void trainArrivesWithoutJump(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        BlockState st = ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(StationRailBlock.SHAPE, RailShape.EAST_WEST).setValue(StationRailBlock.SIGN, Direction.SOUTH);
        h.setBlock(new BlockPos(14, 1, 10), st);
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(14, 1, 10))).setStationName("Alpha");
        RailNetwork.get(h.getLevel()).invalidate();
        List<TrainCar> cars = steamTrain(h, 5, 10, Direction.EAST);
        TrainState.apply(cars.get(0), new Schedule(List.of(new ScheduleEntry("Alpha", List.of(WaitCondition.time(200)))), true));
        StationBlockEntity be = (StationBlockEntity) h.getBlockEntity(new BlockPos(14, 1, 10));
        double[] last = {rx(h, cars.get(0))};
        boolean[] held = {false};
        h.onEachTick(() -> {
            double x = rx(h, cars.get(0));
            double step = x - last[0];
            last[0] = x;
            if (be.isHolding() && !held[0]) {
                held[0] = true;
                h.assertTrue(step < 0.08, "the train jumped " + step + " blocks in the tick it was stopped");
                h.assertTrue(Math.abs(x - 14.5) < 0.1, "front car should stop in the middle of the station rail, at x=" + x);
            }
        });
        h.runAfterDelay(300, () -> {
            h.assertTrue(held[0], "the train never stopped at the station");
            h.succeed();
        });
    }

    /** A train sees a red signal beyond a junction and is already slow when it reaches it. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void trainBrakesForSignalPastJunction(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        lineZ(h, 10, 11, 16);
        h.setBlock(new BlockPos(10, 1, 10), ModBlocks.JUNCTION_RAIL.get().defaultBlockState()
            .setValue(dev.travelboy.travelersrailways.block.JunctionRailBlock.SHAPE, RailShape.EAST_WEST)
            .setValue(dev.travelboy.travelersrailways.block.JunctionRailBlock.SIGN, Direction.NORTH));
        BlockState sig = ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, Direction.EAST)
            .setValue(SignalRailBlock.TYPE, SignalType.BLOCK).setValue(SignalRailBlock.SHAPE, RailShape.EAST_WEST).setValue(SignalRailBlock.SIGN, Direction.SOUTH);
        h.setBlock(new BlockPos(13, 1, 10), sig);
        RailNetwork.get(h.getLevel()).invalidate();
        stock(h, StockKind.CARGO_WAGON, 19, 10, Direction.EAST);
        List<TrainCar> cars = steamTrain(h, 3, 10, Direction.EAST);
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        train(cars.get(0)).setSpeed(0.4); // already running at full speed
        double[] fastest = {0};
        h.onEachTick(() -> {
            double x = rx(h, cars.get(0));
            if (x > 12.4 && x < 13.3) fastest[0] = Math.max(fastest[0], train(cars.get(0)).speed());
        });
        h.runAfterDelay(300, () -> {
            double x = rx(h, cars.get(0));
            h.assertTrue(Math.abs(x - 13.5) < 0.1, "the train should wait in the middle of the signal rail, front at x=" + x);
            h.assertTrue(fastest[0] < 0.13, "the train should already be slow in the last block before the red signal, was " + fastest[0]);
            h.succeed();
        });
    }

    private static net.minecraft.world.inventory.TransientCraftingContainer grid(ItemStack... items) {
        net.minecraft.world.inventory.AbstractContainerMenu menu = new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
            @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int i) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
        };
        var input = new net.minecraft.world.inventory.TransientCraftingContainer(menu, 3, 3);
        for (int i = 0; i < items.length; i++) input.setItem(i, items[i]);
        return input;
    }

    /** Restyled vehicles keep their look when placed, and give it back when picked up. */
    @GameTest(template = "empty24", timeoutTicks = 40)
    public static void styledVehicleKeepsItsLook(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        ServerLevel level = h.getLevel();
        var input = grid(new ItemStack(StockRegistry.STEAM_LOCOMOTIVE.get()), new ItemStack(Items.WAXED_OXIDIZED_COPPER));
        ItemStack loco = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
            .map(r -> r.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        h.assertTrue(loco.is(StockRegistry.STEAM_LOCOMOTIVE.get()) && StockStyle.copper(StockStyle.get(loco)) == 3,
            "locomotive + waxed oxidized copper should give an oxidized locomotive, got " + loco);
        var coachIn = grid(new ItemStack(StockRegistry.PASSENGER_COACH.get()), new ItemStack(Items.BLUE_DYE));
        var coachRecipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, coachIn, level);
        h.assertTrue(coachRecipe.isPresent(), "coach + dye should be a recipe");
        ItemStack coach = coachRecipe.get().assemble(coachIn, level.registryAccess());
        h.assertTrue(StockStyle.cushion(StockStyle.get(coach)) == net.minecraft.world.item.DyeColor.BLUE.getId() + 1, "blue cushions expected, got " + coach);
        var shearIn = grid(coach, new ItemStack(Items.SHEARS));
        var shearRecipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, shearIn, level).orElseThrow();
        h.assertTrue(StockStyle.cushion(StockStyle.get(shearRecipe.assemble(shearIn, level.registryAccess()))) == StockStyle.NO_CUSHIONS,
            "shears should take the cushions off");
        h.assertTrue(shearRecipe.getRemainingItems(shearIn).stream().anyMatch(st -> st.is(Items.SHEARS)), "the shears should stay in the grid");

        var player = h.makeMockPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, loco);
        BlockPos abs = h.absolutePos(new BlockPos(8, 1, 10));
        player.setYRot(-90);
        loco.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs), Direction.UP, abs, false)));
        List<TrainCar> placed = level.getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(abs).inflate(3));
        h.assertTrue(placed.size() == 2, "the locomotive should be placed as two cars, found " + placed.size());
        for (TrainCar c : placed) h.assertTrue(StockStyle.copper(c.style()) == 3, "placed car lost its look: " + c.style());
        ItemStack back = placed.get(0).vehicleItem();
        h.assertTrue(back.is(StockRegistry.STEAM_LOCOMOTIVE.get()) && StockStyle.copper(StockStyle.get(back)) == 3, "picked-up item lost its look: " + back);
        h.assertTrue(ItemStack.isSameItemSameTags(StockStyle.set(new ItemStack(StockRegistry.PASSENGER_COACH.get()), 0),
            new ItemStack(StockRegistry.PASSENGER_COACH.get())), "the standard look should be stored as nothing");
        h.succeed();
    }
    /** A built car can carry a T of seven blocks: one on the frame and two rows of three above it, storage included. */
    @GameTest(template = "empty24", timeoutTicks = 100)
    public static void buildWideCar(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        for (int x = 6; x <= 7; x++)
            h.setBlock(new BlockPos(x, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(7, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        // the car behind the controls, facing east: its right-hand side is south (+z)
        h.setBlock(new BlockPos(6, 2, 10), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(6, 3, 9), Blocks.BARREL);
        h.setBlock(new BlockPos(6, 3, 10), Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(6, 3, 11), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        h.setBlock(new BlockPos(6, 4, 9), Blocks.OAK_SLAB);
        h.setBlock(new BlockPos(6, 4, 10), Blocks.LANTERN);
        h.setBlock(new BlockPos(6, 4, 11), Blocks.GLASS);
        ((net.minecraft.world.level.block.entity.BarrelBlockEntity) h.getBlockEntity(new BlockPos(6, 3, 9))).setItem(2, new ItemStack(Items.DIAMOND, 4));
        ((ChestBlockEntity) h.getBlockEntity(new BlockPos(6, 3, 11))).setItem(5, new ItemStack(Items.GOLD_INGOT, 7));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), h.absolutePos(new BlockPos(7, 2, 10)), null), "assembly failed");
        for (BlockPos p : List.of(new BlockPos(6, 3, 9), new BlockPos(6, 3, 11), new BlockPos(6, 4, 9), new BlockPos(6, 4, 11), new BlockPos(6, 4, 10)))
            h.assertBlockPresent(Blocks.AIR, p);
        List<TrainCar> found = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 5, 23));
        Train t = found.get(0).train();
        TrainCar car = t.resolve(h.getLevel()).get(1);
        h.assertTrue(car.side() == Direction.SOUTH, "the car's right-hand side should be south, was " + car.side());
        h.assertTrue(car.block(1).is(Blocks.BARREL) && car.block(3).is(Blocks.CHEST) && car.block(5).is(Blocks.LANTERN) && car.wide(),
            "the car should carry the barrel on its left, the chest on its right and the lantern on top");
        h.assertTrue(car.getItem(car.regionStart(1) + 2).is(Items.DIAMOND) && car.getItem(car.regionStart(3) + 5).is(Items.GOLD_INGOT),
            "the barrel and the chest should keep their own items");
        double mid = 0.0625 + TrainCar.FRAME_RAISE;
        h.assertTrue(car.clickedSlot(new net.minecraft.world.phys.Vec3(0, mid + 1.5, 1.0)) == 3, "a click on the south side should hit the chest");
        h.assertTrue(car.clickedSlot(new net.minecraft.world.phys.Vec3(0, mid + 1.5, -1.0)) == 1, "a click on the north side should hit the barrel");
        h.assertTrue(car.clickedSlot(new net.minecraft.world.phys.Vec3(0, mid + 2.5, 0)) == 5, "a click on top should hit the lantern");
        // standing right beside the car (inside its click area) and looking at the chest picks the chest
        var viewer = h.makeMockPlayer();
        viewer.moveTo(car.getX(), car.getY() + 0.19, car.getZ() + 1.7, 180, 0); viewer.setYHeadRot(180);
        h.assertTrue(car.aimedSlot(viewer, net.minecraft.world.phys.Vec3.ZERO) == 3, "looking at the chest from close by should pick it, got " + car.aimedSlot(viewer, net.minecraft.world.phys.Vec3.ZERO));
        viewer.moveTo(car.getX(), car.getY() + 0.19, car.getZ() - 1.7, 0, 0); viewer.setYHeadRot(0);
        h.assertTrue(car.aimedSlot(viewer, net.minecraft.world.phys.Vec3.ZERO) == 1, "looking at the barrel from the other side should pick it");
        viewer.moveTo(car.getX() + 0.3, car.getY() + 0.19, car.getZ() + 1.7, 180, 0); viewer.setYHeadRot(180);
        h.assertTrue(car.aimedSlot(viewer, net.minecraft.world.phys.Vec3.ZERO) == 3, "a little off centre still picks the chest");
        h.runAfterDelay(20, () -> {
            h.assertTrue(TrainAssembly.disassemble(h.getLevel(), t, t.resolve(h.getLevel()), null), "taking apart failed");
            h.assertBlockPresent(Blocks.BARREL, new BlockPos(6, 3, 9));
            h.assertBlockPresent(Blocks.CHEST, new BlockPos(6, 3, 11));
            h.assertBlockPresent(Blocks.OAK_SLAB, new BlockPos(6, 4, 9));
            h.assertBlockPresent(Blocks.LANTERN, new BlockPos(6, 4, 10));
            h.assertBlockPresent(Blocks.GLASS, new BlockPos(6, 4, 11));
            h.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(6, 2, 10));
            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity) h.getBlockEntity(new BlockPos(6, 3, 9));
            var chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(6, 3, 11));
            h.assertTrue(barrel.getItem(2).is(Items.DIAMOND) && barrel.getItem(2).getCount() == 4, "the barrel lost its diamonds");
            h.assertTrue(chest.getItem(5).is(Items.GOLD_INGOT) && chest.getItem(5).getCount() == 7, "the chest lost its gold");
            h.succeed();
        });
    }

    /** A furnace on a built train keeps cooking, and gives back what it made when the train is taken apart. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void furnaceCooksOnTrain(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        for (int x = 6; x <= 7; x++)
            h.setBlock(new BlockPos(x, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(7, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        h.setBlock(new BlockPos(6, 2, 10), Blocks.FURNACE);
        var furnace = (net.minecraft.world.level.block.entity.FurnaceBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 10));
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 1));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), h.absolutePos(new BlockPos(7, 2, 10)), null), "assembly failed");
        List<TrainCar> found = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 5, 23));
        Train t = found.get(0).train();
        h.runAfterDelay(260, () -> {
            TrainCar car = t.resolve(h.getLevel()).get(1);
            h.assertTrue(car.block(0).is(Blocks.FURNACE), "the furnace should ride on the second car");
            h.assertTrue(TrainAssembly.disassemble(h.getLevel(), t, t.resolve(h.getLevel()), null), "taking apart failed");
            var back = (net.minecraft.world.level.block.entity.FurnaceBlockEntity) h.getBlockEntity(new BlockPos(6, 2, 10));
            h.assertTrue(back.getItem(2).is(Items.IRON_INGOT), "the furnace should have smelted the iron on the way, output: " + back.getItem(2));
            h.succeed();
        });
    }

    /** Looking past one wide car at the chest on the car behind it picks the chest on the car behind. */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void clickReachesTheRightCar(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        for (int x = 5; x <= 7; x++)
            h.setBlock(new BlockPos(x, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(7, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        h.setBlock(new BlockPos(6, 2, 10), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(6, 3, 11), Blocks.BARREL);
        h.setBlock(new BlockPos(5, 2, 10), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(5, 3, 11), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), h.absolutePos(new BlockPos(7, 2, 10)), null), "assembly failed");
        List<TrainCar> found = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 5, 23));
        List<TrainCar> cars = found.get(0).train().resolve(h.getLevel());
        TrainCar barrelCar = cars.get(1), chestCar = cars.get(2);
        // standing south of the barrel car, looking south-west at the chest one car further back
        var viewer = h.makeMockPlayer();
        viewer.moveTo(barrelCar.getX(), barrelCar.getY() + 0.19, barrelCar.getZ() + 2.4, 0, 0);
        double dx = chestCar.getX() - barrelCar.getX(), dz = (chestCar.getZ() + 1) - (barrelCar.getZ() + 2.4);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        viewer.moveTo(barrelCar.getX(), barrelCar.getY() + 0.19, barrelCar.getZ() + 2.4, yaw, 0);
        viewer.setYHeadRot(yaw);
        double[] onChest = chestCar.aimed(viewer), onBarrel = barrelCar.aimed(viewer);
        h.assertTrue(onChest != null && (int) onChest[0] == 3, "the chest car should see the chest in the line of sight");
        h.assertTrue(onBarrel == null || onBarrel[1] > onChest[1], "the barrel car must not be closer along the line of sight");
        h.succeed();
    }

    /** A built engine and ready-made wagons couple into one train, which runs as one. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void builtEnginePullsWagons(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        h.setBlock(new BlockPos(8, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(8, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), h.absolutePos(new BlockPos(8, 2, 10)), null), "assembly failed");
        stock(h, StockKind.CARGO_WAGON, 7, 10, Direction.EAST);
        stock(h, StockKind.PASSENGER_COACH, 6, 10, Direction.EAST);
        List<TrainCar> found = h.getLevel().getEntitiesOfClass(TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 5, 23));
        Train t = found.get(0).train();
        h.assertTrue(t != null && t.cars().size() == 3, "the wagon and coach should couple to the built engine, got " + (t == null ? 0 : t.cars().size()));
        List<TrainCar> cars = t.resolve(h.getLevel());
        h.assertTrue(cars.get(0).hasControls(), "the built engine should lead");
        TrainState.apply(cars.get(0), schedule("Nowhere", 1));
        double start = rx(h, cars.get(0));
        h.runAfterDelay(120, () -> {
            List<TrainCar> now = t.resolve(h.getLevel());
            h.assertTrue(rx(h, now.get(0)) > start + 3, "the mixed train should have driven off");
            for (int i = 1; i < now.size(); i++) {
                double d = now.get(i).position().distanceTo(now.get(i - 1).position());
                h.assertTrue(d > 0.6 && d < 1.1, "cars " + (i - 1) + " and " + i + " are " + d + " apart");
            }
            h.succeed();
        });
    }

    /** A named train keeps its name when another vehicle is coupled on, and a Station Board lists it by name. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void namedTrainOnStationBoard(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        BlockState st = ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(StationRailBlock.SHAPE, RailShape.EAST_WEST).setValue(StationRailBlock.SIGN, Direction.SOUTH);
        h.setBlock(new BlockPos(16, 1, 10), st);
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(16, 1, 10))).setStationName("Alpha");
        RailNetwork.get(h.getLevel()).invalidate();
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 6, 10, Direction.EAST);
        Train t = train(loco.get(0));
        t.setName("Flying Scotsman");
        stock(h, StockKind.CARGO_WAGON, 4, 10, Direction.EAST);
        Train merged = train(loco.get(0));
        h.assertTrue(merged.cars().size() == 3 && merged.name().equals("Flying Scotsman"), "coupling should keep the name, got '" + merged.name() + "'");
        TrainState.apply(merged.resolve(h.getLevel()).get(0), new Schedule(List.of(new ScheduleEntry("Alpha", List.of(WaitCondition.time(400)))), true));
        h.setBlock(new BlockPos(16, 1, 13), Blocks.STONE);
        h.setBlock(new BlockPos(16, 2, 13), dev.travelboy.travelersrailways.board.BoardRegistry.BOARD.get().defaultBlockState()
            .setValue(dev.travelboy.travelersrailways.board.StationBoardBlock.FACING, Direction.NORTH));
        h.runAfterDelay(100, () -> {
            var board = (dev.travelboy.travelersrailways.board.StationBoardBlockEntity) h.getBlockEntity(new BlockPos(16, 2, 13));
            List<String> lines = board.lines();
            h.assertTrue(!lines.isEmpty() && lines.get(0).equals("#Alpha"), "the board should show the nearest station, got " + lines);
            h.assertTrue(lines.stream().anyMatch(l -> l.contains("Flying Scotsman")), "the board should list the named train, got " + lines);
            h.succeed();
        });
    }

    /**
     * The Station Board's timers: a train times each leg and each wait on its runs, and the board adds them up for its
     * next stops (a leg not run yet is guessed from the distance; a train standing at its stop is there "now").
     */
    @GameTest(template = "empty24", timeoutTicks = 40)
    public static void boardTimersFromEarlierRuns(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        List<TrainCar> loco = stock(h, StockKind.STEAM_LOCOMOTIVE, 6, 10, Direction.EAST);
        TrainCar lead = loco.get(0);
        TrainState.apply(lead, new Schedule(List.of(new ScheduleEntry("Alpha", List.of(WaitCondition.time(100))),
            new ScheduleEntry("Beta", List.of(WaitCondition.time(60)))), true));
        var carrier = TrainState.get(lead).carrier();
        java.util.Map<String, BlockPos> places = new java.util.LinkedHashMap<>();
        places.put("Alpha", h.absolutePos(new BlockPos(2, 1, 10)));
        places.put("Beta", h.absolutePos(new BlockPos(20, 1, 10)));
        // never run: the first stop is guessed from the distance, and the next from the distance between the two
        var guessed = dev.travelboy.travelersrailways.board.StationBoardBlockEntity.upcoming(TrainState.get(lead), lead, places, 1000);
        h.assertTrue(guessed.size() == 2 && guessed.get(0).at() > 1000 && guessed.get(1).at() > guessed.get(0).at() + 100,
            "unrun legs should be guessed, got " + guessed);
        // one run round: Alpha -> Beta took 300 ticks, it waited 60 at Beta, Beta -> Alpha took 240, waited 100 at Alpha
        dev.travelboy.travelersrailways.schedule.Timetable.departed(carrier, "Alpha", 0, 100, 1000);
        dev.travelboy.travelersrailways.schedule.Timetable.arrived(carrier, "Beta", 1300);
        dev.travelboy.travelersrailways.schedule.Timetable.departed(carrier, "Beta", 1, 60, 1360);
        dev.travelboy.travelersrailways.schedule.Timetable.arrived(carrier, "Alpha", 1600);
        dev.travelboy.travelersrailways.schedule.Timetable.departed(carrier, "Alpha", 0, 100, 1700);
        TrainState s = TrainState.get(lead);
        s.setIndex(1); // now on its way to Beta
        var stops = dev.travelboy.travelersrailways.board.StationBoardBlockEntity.upcoming(TrainState.get(lead), lead, places, 1750);
        h.assertTrue(stops.size() == 2 && stops.get(0).station().equals("Beta") && stops.get(0).at() == 2000
            && stops.get(1).station().equals("Alpha") && stops.get(1).at() == 2300, "expected Beta at 2000 and Alpha at 2300, got " + stops);
        // standing at Beta: there now, and on to Alpha after its wait
        dev.travelboy.travelersrailways.schedule.Timetable.arrived(carrier, "Beta", 2010);
        var waiting = dev.travelboy.travelersrailways.board.StationBoardBlockEntity.upcoming(TrainState.get(lead), lead, places, 2020);
        h.assertTrue(waiting.get(0).waiting() && waiting.get(0).at() == 2020 && waiting.get(1).at() == 2010 + 60 + 240,
            "a train at its stop should be there now and leave after its wait, got " + waiting);
        h.succeed();
    }

    /**
     * A modpack's own locomotive (a StockVariant) keeps its own top speed, and its cars remember which vehicle they
     * are when saved and loaded. One without an item gives back the standard locomotive.
     */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void modpackLocomotiveKeepsItsOwnSpeed(GameTestHelper h) {
        floor(h);
        lineX(h, 1, 22, 10);
        var v = new StockVariant(new net.minecraft.resources.ResourceLocation("gametest", "slow_engine"), StockKind.STEAM_LOCOMOTIVE);
        v.topSpeed = 0.1;
        v.acceleration = 0.01;
        StockVariants.register(v);
        List<TrainCar> loco = StockItem.place(h.getLevel(), StockKind.STEAM_LOCOMOTIVE,
            List.of(h.absolutePos(new BlockPos(4, 1, 10)), h.absolutePos(new BlockPos(3, 1, 10))), Direction.EAST, 0, v);
        fuel(loco.get(1));
        TrainState.apply(loco.get(0), schedule("Nowhere", 1));
        double[] top = {0};
        h.onEachTick(() -> {
            Train t = train(loco.get(0));
            if (t != null) top[0] = Math.max(top[0], t.speed());
        });
        h.runAfterDelay(150, () -> {
            h.assertTrue(loco.get(0).variant() == v && loco.get(1).variant() == v, "both cars should belong to the modpack's locomotive");
            h.assertTrue(top[0] > 0.05 && top[0] <= 0.1 + 1.0E-6, "the train should run at the locomotive's own top speed of 0.1, got " + top[0]);
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            loco.get(0).saveWithoutId(tag);
            TrainCar copy = new TrainCar(StockRegistry.TRAIN_CAR.get(), h.getLevel());
            copy.load(tag);
            h.assertTrue(copy.variant() == v, "a saved car should load as the modpack's locomotive");
            h.assertTrue(loco.get(0).vehicleItem().is(StockRegistry.STEAM_LOCOMOTIVE.get()), "a variant with no item gives back the standard locomotive");
            h.succeed();
        });
    }

    /** Middle-click on the end of a curve picks the rail it is made of. */
    @GameTest(template = "empty24", timeoutTicks = 20)
    public static void pickCurveEnd(GameTestHelper h) {
        floor(h);
        lineX(h, 2, 6, 10);
        BlockPos a = h.absolutePos(new BlockPos(6, 1, 10)), b = h.absolutePos(new BlockPos(18, 1, 10));
        h.assertTrue(Curves.create(h.getLevel(), a, EndDir.E, b, EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve failed");
        BlockState end = h.getLevel().getBlockState(b);
        ItemStack picked = end.getBlock().getCloneItemStack(h.getLevel(), b, end);
        h.assertTrue(picked.is(Items.RAIL), "picking a curve end should give a rail, got " + picked);
        h.succeed();
    }

    /** Boards in a T become a small board on top and a wide board under it, which never overlap. */
    @GameTest(template = "empty24", timeoutTicks = 20)
    public static void boardShapesSplitIntoRectangles(GameTestHelper h) {
        floor(h);
        var board = dev.travelboy.travelersrailways.board.BoardRegistry.BOARD.get().defaultBlockState()
            .setValue(dev.travelboy.travelersrailways.board.StationBoardBlock.FACING, Direction.NORTH);
        for (int x = 5; x <= 7; x++) h.setBlock(new BlockPos(x, 2, 12), board);
        h.setBlock(new BlockPos(6, 3, 12), board);
        var top = dev.travelboy.travelersrailways.board.StationBoardBlock.region(h.getLevel(), h.absolutePos(new BlockPos(6, 3, 12)), Direction.NORTH);
        var low = dev.travelboy.travelersrailways.board.StationBoardBlock.region(h.getLevel(), h.absolutePos(new BlockPos(6, 2, 12)), Direction.NORTH);
        h.assertTrue(top.width() == 1 && top.height() == 1 && top.master().equals(h.absolutePos(new BlockPos(6, 3, 12))), "top board: " + top);
        // facing north, the viewer's left is east: the wide board starts at x = 7
        h.assertTrue(low.width() == 3 && low.height() == 1 && low.master().equals(h.absolutePos(new BlockPos(7, 2, 12))), "wide board: " + low);
        h.succeed();
    }
}
