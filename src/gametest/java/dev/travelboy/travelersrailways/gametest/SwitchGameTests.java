package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalBlockEntity;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.SignalType;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.curve.CurvePlacement;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.rail.RailGeometry;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.rail.Switches;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.schedule.WaitCondition;
import dev.travelboy.travelersrailways.stock.StockItem;
import dev.travelboy.travelersrailways.stock.StockKind;
import dev.travelboy.travelersrailways.stock.TrainCar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Junctions that are easy to build, signals that give out redstone, and switches where track splits off a line or a curve. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class SwitchGameTests {
    private static void floor(GameTestHelper h) {
        CurveGameTests.clearArea(h);
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y < 5; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }

    private static void rail(GameTestHelper h, int x, int z, RailShape shape) {
        BlockState s = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), s, 2);
    }

    private static void lineX(GameTestHelper h, int x1, int x2, int z) {
        for (int x = x1; x <= x2; x++) rail(h, x, z, RailShape.EAST_WEST);
    }

    private static void lineZ(GameTestHelper h, int x, int z1, int z2) {
        for (int z = z1; z <= z2; z++) rail(h, x, z, RailShape.NORTH_SOUTH);
    }

    private static void station(GameTestHelper h, int x, int z, RailShape shape, String name) {
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(StationRailBlock.SHAPE, shape)
            .setValue(StationRailBlock.SIGN, shape == RailShape.EAST_WEST ? Direction.NORTH : Direction.EAST), 3);
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(x, 1, z))).setStationName(name);
    }

    private static List<TrainCar> loco(GameTestHelper h, int x, int z, Direction forward) {
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < StockKind.STEAM_LOCOMOTIVE.parts.size(); i++) spots.add(h.absolutePos(new BlockPos(x, 1, z).relative(forward.getOpposite(), i)));
        List<TrainCar> cars = StockItem.place(h.getLevel(), StockKind.STEAM_LOCOMOTIVE, spots, forward);
        cars.get(1).setItem(0, new ItemStack(Items.COAL, 64));
        return cars;
    }

    private static Schedule goTo(String station) {
        return new Schedule(List.of(new ScheduleEntry(station, List.of(WaitCondition.time(2000)))), true);
    }

    private static double rx(GameTestHelper h, TrainCar c) {
        return c.getX() - h.absolutePos(BlockPos.ZERO).getX();
    }

    private static double rz(GameTestHelper h, TrainCar c) {
        return c.getZ() - h.absolutePos(BlockPos.ZERO).getZ();
    }

    // ------------------------------------------------------------------ junctions

    /** A rail laid beside a junction is turned to point into it, so the junction counts it as a way out. */
    @GameTest(template = "empty24")
    public static void railBesideJunctionJoinsIt(GameTestHelper h) {
        floor(h);
        lineZ(h, 6, 2, 10);
        h.getLevel().setBlock(h.absolutePos(new BlockPos(6, 1, 6)), ModBlocks.JUNCTION_RAIL.get().defaultBlockState()
            .setValue(JunctionRailBlock.SHAPE, RailShape.NORTH_SOUTH), 3);
        // a branch rail laid east of it, lying the wrong way (as a lone vanilla rail does: north-south)
        h.getLevel().setBlock(h.absolutePos(new BlockPos(7, 1, 6)), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH), 3);
        BlockPos j = h.absolutePos(new BlockPos(6, 1, 6));
        h.assertTrue(RailGeometry.connectedSides(h.getLevel(), j).size() == 3,
            "the branch rail should point into the junction, ways: " + RailGeometry.connectedSides(h.getLevel(), j));
        h.assertTrue(h.getBlockState(new BlockPos(7, 1, 6)).getValue(RailBlock.SHAPE) == RailShape.EAST_WEST, "the branch rail should lie east-west");
        // a rail already part of another line is left alone
        lineZ(h, 9, 2, 10);
        h.succeed();
    }

    // ------------------------------------------------------------------ signals

    /** While a train is in the section ahead, a signal powers the block under it and the side of its post. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void signalGivesRedstoneWhileOccupied(GameTestHelper h) {
        floor(h);
        lineX(h, 2, 20, 8);
        BlockPos sig = new BlockPos(6, 1, 8);
        h.getLevel().setBlock(h.absolutePos(sig), ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, Direction.EAST)
            .setValue(SignalRailBlock.SHAPE, RailShape.EAST_WEST).setValue(SignalRailBlock.SIGN, Direction.NORTH).setValue(SignalRailBlock.TYPE, SignalType.BLOCK), 3);
        RailNetwork.get(h.getLevel()).invalidate();
        BlockPos abs = h.absolutePos(sig);
        h.runAfterDelay(30, () -> {
            h.assertTrue(h.getLevel().getDirectSignalTo(abs.below()) == 0, "no train: the block under the signal should not be powered");
            Minecart cart = new Minecart(h.getLevel(), abs.getX() + 6.5, abs.getY(), abs.getZ() + 0.5);
            h.getLevel().addFreshEntity(cart);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(h.getLevel().getDirectSignalTo(abs.below()) == 15, "a cart in the section: the block under the signal should be powered");
            h.assertTrue(h.getLevel().getSignal(abs, Direction.SOUTH) == 15, "a cart in the section: the side of the post should be powered");
            h.assertTrue(h.getLevel().getSignal(abs, Direction.WEST) == 0, "the signal must not power the track beside it");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ a switch where a curve leaves a line of rails

    /** Builds a line of rails along z=3 and a curve leaving it at x=5 going east, bending south to (14, 12); rails on south. */
    private static BlockPos turnout(GameTestHelper h) {
        floor(h);
        lineX(h, 0, 23, 3);
        BlockPos a = new BlockPos(5, 1, 3), b = new BlockPos(14, 1, 12);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.E, h.absolutePos(b), EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null,
            "the curve couldn't leave the line: " + Curves.check(h.getLevel(), h.absolutePos(a), EndDir.E, h.absolutePos(b), EndDir.N));
        lineZ(h, 14, 13, 23);
        station(h, 20, 3, RailShape.EAST_WEST, "East");
        station(h, 14, 19, RailShape.NORTH_SOUTH, "South");
        RailNetwork.get(h.getLevel()).invalidate();
        return h.absolutePos(a);
    }

    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void switchSendsTrainDownTheCurve(GameTestHelper h) {
        BlockPos a = turnout(h);
        var sw = Switches.layout(h.getLevel(), a);
        h.assertTrue(sw != null && sw.trunk() == Direction.WEST, "where the curve leaves the line should be a switch, trunk west: " + sw);
        List<TrainCar> cars = loco(h, 2, 3, Direction.EAST);
        TrainState.apply(cars.get(0), goTo("South"));
        h.runAfterDelay(550, () -> {
            TrainCar front = cars.get(0);
            h.assertTrue(Math.abs(rx(h, front) - 14.5) < 0.3 && rz(h, front) > 16, "the train should have taken the curve to South, front at "
                + rx(h, front) + ", " + rz(h, front));
            h.succeed();
        });
    }

    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void switchLetsTrainGoStraightOn(GameTestHelper h) {
        turnout(h);
        List<TrainCar> cars = loco(h, 2, 3, Direction.EAST);
        TrainState.apply(cars.get(0), goTo("East"));
        h.runAfterDelay(450, () -> {
            TrainCar front = cars.get(0);
            h.assertTrue(Math.abs(rx(h, front) - 20.5) < 0.3 && Math.abs(rz(h, front) - 3.5) < 0.2, "the train should have gone straight on to East, front at "
                + rx(h, front) + ", " + rz(h, front));
            h.succeed();
        });
    }

    /** A Junction Sign goes on a switch's end block, on the side away from the branch; its plate follows the trains. */
    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void junctionSignOnSwitchShowsTheWay(GameTestHelper h) {
        BlockPos a = turnout(h);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.travelboy.travelersrailways.init.ModItems.JUNCTION_SIGN.get()));
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(a), Direction.UP, a, false);
        var result = player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        var be = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(a);
        h.assertTrue(result.consumesAction() && be.signSide() == Direction.NORTH, "the sign should stand on the north side, away from the branch: " + be.signSide());
        h.assertTrue(player.getMainHandItem().isEmpty(), "the sign should have been used up");
        List<TrainCar> cars = loco(h, 2, 3, Direction.EAST);
        TrainState.apply(cars.get(0), goTo("South"));
        h.runAfterDelay(250, () -> {
            h.assertTrue(be.signRoute() == RailShape.SOUTH_WEST, "the plate should show the way to the branch, shows " + be.signRoute());
            h.succeed();
        });
    }

    /** A train coming up the branch goes on along the trunk (back the way the line came). */
    @GameTest(template = "empty24", timeoutTicks = 700)
    public static void switchTakesTrainFromBranchOntoTrunk(GameTestHelper h) {
        turnout(h);
        station(h, 1, 3, RailShape.EAST_WEST, "West");
        RailNetwork.get(h.getLevel()).invalidate();
        List<TrainCar> cars = loco(h, 14, 21, Direction.NORTH);
        TrainState.apply(cars.get(0), goTo("West"));
        h.runAfterDelay(650, () -> {
            TrainCar front = cars.get(0);
            h.assertTrue(Math.abs(rx(h, front) - 1.5) < 0.3 && Math.abs(rz(h, front) - 3.5) < 0.2, "the train should have come off the branch to West, front at "
                + rx(h, front) + ", " + rz(h, front));
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ a branch off a curve (a wye)

    @GameTest(template = "empty24", timeoutTicks = 800)
    public static void branchOffACurveKeepsItAndRoutes(GameTestHelper h) {
        floor(h);
        lineZ(h, 2, 0, 1);
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(12, 1, 12);
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(a), EndDir.S, h.absolutePos(b), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        lineX(h, 13, 23, 12);
        station(h, 20, 12, RailShape.EAST_WEST, "Main");
        var be = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getBlockEntity(a);
        var c = be.connectionTo(h.absolutePos(b));
        var before = c.geometry(h.absolutePos(a));
        // sneak-right-click the curve near its start, holding rails, looking south: a branch starts there
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        player.setYRot(0);
        player.setXRot(30);
        boolean owner = h.absolutePos(a).asLong() < h.absolutePos(b).asLong();
        BlockPos own = owner ? h.absolutePos(a) : h.absolutePos(b), oth = owner ? h.absolutePos(b) : h.absolutePos(a);
        int n = Curves.segments(((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(own)).connectionTo(oth), own);
        int section = owner ? 3 : n - 4;
        h.assertTrue(Curves.branchAt(h.getLevel(), own, oth, section, player, InteractionHand.MAIN_HAND), "branching off the curve failed");
        var start = CurvePlacement.selection(player.getMainHandItem());
        h.assertTrue(start != null, "a new piece should have been started from the curve");
        // the curve keeps exactly its shape: the two halves trace the same track
        var jbe = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(start.pos());
        for (var half : jbe.connections()) {
            var g = half.geometry(start.pos());
            for (double s = 0; s <= g.length; s += 0.5) {
                var p = g.pointAt(s);
                double best = Double.MAX_VALUE;
                for (double u = 0; u <= before.length; u += 0.02) best = Math.min(best, before.pointAt(u).distanceTo(p));
                h.assertTrue(best < 0.03, "the curve changed shape by " + best);
            }
        }
        // the branch: on south, where the curve turns away east, to rails running south
        BlockPos end = new BlockPos(3, 1, 20);
        h.assertTrue(Curves.create(h.getLevel(), start.pos(), start.dir(), h.absolutePos(end), EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null,
            "the branch couldn't be built: " + Curves.check(h.getLevel(), start.pos(), start.dir(), h.absolutePos(end), EndDir.N));
        lineZ(h, 3, 21, 23);
        station(h, 3, 22, RailShape.NORTH_SOUTH, "Branch");
        RailNetwork.get(h.getLevel()).invalidate();
        h.assertTrue(Switches.layout(h.getLevel(), start.pos()) != null, "the joint should be a switch now");
        // a Junction Sign on the joint: the joint has no shape, so the click lands on the ground under it
        var signer = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        signer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dev.travelboy.travelersrailways.init.ModItems.JUNCTION_SIGN.get()));
        BlockPos ground = start.pos().below();
        var signHit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(ground.getX() + 0.4, ground.getY() + 1, ground.getZ() + 0.6), Direction.UP, ground, false);
        var signed = signer.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(signer, InteractionHand.MAIN_HAND, signHit));
        h.assertTrue(signed.consumesAction() && jbe.signSide() != null && signer.getMainHandItem().isEmpty(),
            "a Junction Sign should go on the joint where the branch leaves: " + signed + ", side " + jbe.signSide());
        RailShape straightOn = jbe.signRoute();
        List<TrainCar> one = loco(h, 2, 1, Direction.SOUTH);
        TrainState.apply(one.get(0), goTo("Branch"));
        h.runAfterDelay(700, () -> {
            TrainCar front = one.get(0);
            h.assertTrue(Math.abs(rx(h, front) - 3.5) < 0.3 && rz(h, front) > 20.5, "the train should have taken the branch, front at "
                + rx(h, front) + ", " + rz(h, front));
            h.assertTrue(jbe.signRoute() != straightOn, "the plate should show the way to the branch, still shows " + jbe.signRoute());
            // sneak and right-click the ground there with an empty hand: the sign comes off
            signer.setShiftKeyDown(true);
            var event = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(signer, InteractionHand.MAIN_HAND, ground, signHit);
            dev.travelboy.travelersrailways.block.TrackAnchorBlock.onRightClickBlock(event);
            h.assertTrue(event.isCanceled() && jbe.signSide() == null, "the sign should come off the joint");
            h.succeed();
        });
    }

    /** Only one branch leaves from one spot: a second can't start on the rails next to a split, further along it can. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void oneBranchPerSpotOnACurve(GameTestHelper h) {
        floor(h);
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(12, 1, 12));
        h.assertTrue(Curves.create(h.getLevel(), a, EndDir.S, b, EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        player.setYRot(0);
        player.setXRot(30);
        BlockPos own = a.asLong() < b.asLong() ? a : b, oth = own.equals(a) ? b : a;
        int n = Curves.segments(((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(own)).connectionTo(oth), own);
        h.assertTrue(Curves.branchAt(h.getLevel(), own, oth, own.equals(a) ? 3 : n - 4, player, InteractionHand.MAIN_HAND), "the first branch failed");
        var start = CurvePlacement.selection(player.getMainHandItem());
        BlockPos joint = start.pos();
        h.assertTrue(Curves.create(h.getLevel(), joint, start.dir(), h.absolutePos(new BlockPos(3, 1, 20)), EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null,
            "the branch couldn't be built");
        h.assertTrue(Switches.layout(h.getLevel(), joint) != null, "the joint should be a switch");
        var jbe = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(joint);
        int ways = jbe.connections().size();
        // every piece leaving the split: its first two rails beside the split can't take another branch
        for (var conn : new ArrayList<>(jbe.connections())) {
            BlockPos o = conn.ownedBy(joint) ? joint : conn.other(), far = o.equals(joint) ? conn.other() : joint;
            var oc = ((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(o)).connectionTo(far);
            int m = Curves.segments(oc, o);
            for (int k = 0; k < 2; k++) {
                int sec = o.equals(joint) ? k : m - 1 - k;
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
                h.assertFalse(Curves.branchAt(h.getLevel(), o, far, sec, player, InteractionHand.MAIN_HAND),
                    "a second branch started " + (k + 1) + " rails from the split (towards " + conn.other() + ")");
            }
        }
        h.assertTrue(jbe.connections().size() == ways && Switches.layout(h.getLevel(), joint) != null, "the split changed");
        // further along the curve a new branch still starts
        // (the split is 3 rails from a, so the piece on to b is the long one)
        var toFar = jbe.connections().stream().filter(cc -> cc.other().equals(b)).findFirst().orElseThrow();
        BlockPos o = toFar.ownedBy(joint) ? joint : toFar.other(), far = o.equals(joint) ? toFar.other() : joint;
        int m = Curves.segments(((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(o)).connectionTo(far), o);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        h.assertTrue(Curves.branchAt(h.getLevel(), o, far, m / 2, player, InteractionHand.MAIN_HAND), "a branch further along the curve should still start");
        h.succeed();
    }

    /** A curve, a branch off it: returns {joint, branch end}; the curve runs from (2,1,2) south to (12,1,12) west. */
    private static BlockPos[] wye(GameTestHelper h, net.minecraft.world.entity.player.Player player) {
        floor(h);
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(12, 1, 12));
        h.assertTrue(Curves.create(h.getLevel(), a, EndDir.S, b, EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        player.setYRot(0);
        player.setXRot(30);
        BlockPos own = a.asLong() < b.asLong() ? a : b, oth = own.equals(a) ? b : a;
        int n = Curves.segments(((dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(own)).connectionTo(oth), own);
        h.assertTrue(Curves.branchAt(h.getLevel(), own, oth, own.equals(a) ? 3 : n - 4, player, InteractionHand.MAIN_HAND), "the branch failed");
        var start = CurvePlacement.selection(player.getMainHandItem());
        BlockPos end = h.absolutePos(new BlockPos(3, 1, 20));
        h.assertTrue(Curves.create(h.getLevel(), start.pos(), start.dir(), end, EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "the branch couldn't be built");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        return new BlockPos[] {start.pos(), end};
    }

    /** Only one curve on a curve: a branch off a branch is refused heading on from it, allowed heading back. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void onlyOneCurveOnACurve(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        BlockPos[] w = wye(h, player);
        BlockPos joint = w[0], end = w[1];
        var jbe = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(joint);
        // the branch piece, from its owner end, and the middle of it
        var toEnd = jbe.connectionTo(end);
        BlockPos own = toEnd.ownedBy(joint) ? joint : end, oth = own.equals(joint) ? end : joint;
        var c = own.equals(joint) ? toEnd : toEnd.reversed(joint);
        int n = Curves.segments(c, own), mid = n / 2;
        var g = c.geometry(own);
        double[] r = Curves.sectionRange(own, c, mid);
        net.minecraft.world.phys.Vec3 tan = g.tangentAt((r[0] + r[1]) / 2);
        // tangent points from the owner end to the other; "towards the joint" is along it if the joint is the other end
        net.minecraft.world.phys.Vec3 toJoint = own.equals(joint) ? tan.scale(-1) : tan;
        // heading on, away from the joint: this curve carries on from the first one there, so a third would follow
        look(player, toJoint.scale(-1));
        h.assertFalse(Curves.branchAt(h.getLevel(), own, oth, mid, player, InteractionHand.MAIN_HAND), "a branch off the branch, heading on, should be refused");
        h.assertTrue(jbe.connections().size() == 3, "nothing should have changed at the joint");
        // a new curve from the branch's rail end block is fine: an end block is a rail
        var fromEnd = Curves.check(h.getLevel(), end, EndDir.S, h.absolutePos(new BlockPos(10, 1, 22)), EndDir.W);
        h.assertTrue(fromEnd == null || !(fromEnd.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
            && tc.getKey().equals("travelersrailways.curve.chain_limit")), "a curve may start from a curve's end block: " + fromEnd);
        // heading back towards the joint: only the branch is behind it
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 64));
        look(player, toJoint);
        h.assertTrue(Curves.branchAt(h.getLevel(), own, oth, mid, player, InteractionHand.MAIN_HAND), "a branch off the branch, heading back, should start");
        h.succeed();
    }

    private static void look(net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.Vec3 dir) {
        player.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
        player.setXRot(30);
    }

    /** Sneak-left-click: the curve comes up with the branch built on from it; rail end blocks become plain rails. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void sneakBreakTakesTheCurveAndItsBranch(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        BlockPos[] w = wye(h, player);
        BlockPos joint = w[0], end = w[1];
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(12, 1, 12));
        // aim at the first half of the curve
        var jbe = (dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity) h.getLevel().getBlockEntity(joint);
        h.assertTrue(jbe.connectionTo(a) != null, "the curve should run from its start to the joint");
        BlockPos own = a.asLong() < joint.asLong() ? a : joint, oth = own.equals(a) ? joint : a;
        h.assertTrue(Curves.attached(h.getLevel(), own, oth).size() == 3, "three pieces should be attached: " + Curves.attached(h.getLevel(), own, oth).size());
        h.assertTrue(Curves.breakAttached(h.getLevel(), own, oth, player), "breaking failed");
        for (BlockPos p : new BlockPos[] {a, b, joint, end})
            h.assertFalse(h.getLevel().getBlockEntity(p) instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity be && !be.connections().isEmpty(),
                "track left at " + p);
        h.assertTrue(h.getLevel().getBlockState(a).is(net.minecraft.tags.BlockTags.RAILS) && h.getLevel().getBlockState(end).is(net.minecraft.tags.BlockTags.RAILS),
            "the end blocks should be plain rails now");
        h.assertTrue(h.getLevel().getBlockState(joint).isAir(), "the joint should be gone");
        h.succeed();
    }

    // ------------------------------------------------------------------ Railcraft Reborn's switch tracks

    /** A scheduled train is sent the right way at a Railcraft turnout: the switch is thrown for it. */
    @GameTest(template = "empty24", timeoutTicks = 600)
    public static void railcraftTurnoutIsThrownForTrain(GameTestHelper h) {
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("railcraft", "iron_turnout_track"));
        if (block == Blocks.AIR) { h.succeed(); return; } // Railcraft isn't installed
        floor(h);
        BlockPos p = new BlockPos(11, 1, 11), abs = h.absolutePos(p);
        h.getLevel().setBlock(abs, block.defaultBlockState(), 3);
        BlockState t = h.getLevel().getBlockState(abs);
        Direction trunk = dev.travelboy.travelersrailways.rail.RailcraftSwitches.trunk(h.getLevel(), abs, t);
        var sides = dev.travelboy.travelersrailways.rail.RailcraftSwitches.sides(h.getLevel(), abs, t);
        h.assertTrue(trunk != null && sides.size() == 3 && sides.contains(trunk.getOpposite()), "a turnout should have a trunk and two legs: " + trunk + " " + sides);
        Direction branch = null;
        for (Direction d : sides) if (d.getAxis() != trunk.getAxis()) branch = d;
        for (Direction d : sides) {
            RailShape shape = d.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
            for (int i = 1; i <= 9; i++) {
                BlockPos q = p.relative(d, i);
                h.getLevel().setBlock(h.absolutePos(q), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape), 2);
            }
        }
        BlockPos ahead = p.relative(trunk.getOpposite(), 7), side = p.relative(branch, 7);
        station(h, ahead.getX(), ahead.getZ(), trunk.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH, "Ahead");
        station(h, side.getX(), side.getZ(), branch.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH, "Side");
        RailNetwork.get(h.getLevel()).invalidate();
        BlockPos startAt = p.relative(trunk, 5);
        List<TrainCar> cars = loco(h, startAt.getX(), startAt.getZ(), trunk.getOpposite());
        TrainState.apply(cars.get(0), goTo("Side"));
        BlockPos sideAbs = h.absolutePos(side);
        h.runAfterDelay(500, () -> {
            TrainCar front = cars.get(0);
            h.assertTrue(front.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(sideAbs)) < 0.6,
                "the train should have been switched onto the branch to Side, front at " + rx(h, front) + ", " + rz(h, front));
            h.succeed();
        });
    }
}
