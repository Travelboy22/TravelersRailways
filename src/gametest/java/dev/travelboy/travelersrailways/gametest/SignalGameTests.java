package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.block.SignalBlockEntity;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.SignalType;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Dev-only tests for the OpenTTD-style signal types (path, one-way path, entry/exit/combo pre-signals). */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class SignalGameTests {

    /** The test world is kept between runs: remove carts and items an earlier run left in this test's area. */
    static void clearArea(GameTestHelper h) {
        var box = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 8, 23).inflate(1);
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, box)) {
            if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        }
    }

    private static void floor(GameTestHelper h) {
        clearArea(h);
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static void rail(GameTestHelper h, int x, int z, RailShape shape) {
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape), 2);
    }

    private static void line(GameTestHelper h, int x1, int z1, int x2, int z2) {
        RailShape s = x1 == x2 ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) rail(h, x, z, s);
    }

    private static void set(GameTestHelper h, int x, int z, BlockState state) {
        h.getLevel().setBlock(h.absolutePos(new BlockPos(x, 1, z)), state, 2);
    }

    private static BlockState signal(Direction facing, SignalType type) {
        return ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, facing).setValue(SignalRailBlock.TYPE, type)
            .setValue(SignalRailBlock.SHAPE, facing.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH)
            .setValue(SignalRailBlock.SIGN, facing.getClockWise());
    }

    private static Minecart cart(GameTestHelper h, int x, int z, double vx, double vz) {
        Minecart c = EntityType.MINECART.create(h.getLevel());
        Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 1, z)));
        c.setPos(p.x, p.y, p.z);
        c.setDeltaMovement(vx, 0, vz);
        h.getLevel().addFreshEntity(c);
        return c;
    }

    private static void station(GameTestHelper h, int x, int z, RailShape shape, String name) {
        set(h, x, z, ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(dev.travelboy.travelersrailways.block.StationRailBlock.SHAPE, shape));
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(x, 1, z))).setStationName(name);
    }

    /**
     * A path signal in front of a junction splitting into two platforms ("Platform A", "Platform B").
     * Trains heading for "Platform*" each get their own platform; a second train must wait while the first one's
     * path still holds the junction block, and then takes the other platform.
     */
    private static void buildPlatforms(GameTestHelper h) {
        floor(h);
        line(h, 4, 1, 4, 5);
        set(h, 4, 4, signal(Direction.SOUTH, SignalType.PATH));
        set(h, 4, 6, ModBlocks.JUNCTION_RAIL.get().defaultBlockState());
        line(h, 4, 7, 4, 20);                 // platform A straight on
        line(h, 5, 6, 10, 6);                 // branch east
        rail(h, 11, 6, RailShape.SOUTH_WEST);
        line(h, 11, 7, 11, 20);               // platform B
        station(h, 4, 14, RailShape.NORTH_SOUTH, "Platform A");
        station(h, 11, 14, RailShape.NORTH_SOUTH, "Platform B");
        set(h, 4, 18, signal(Direction.SOUTH, SignalType.PATH));
        set(h, 11, 18, signal(Direction.SOUTH, SignalType.PATH));
        RailNetwork.get(h.getLevel()).invalidate();
    }

    private static void schedule(Minecart c, String station) {
        TrainState.apply(c, new Schedule(List.of(new ScheduleEntry(station, List.of())), true));
    }

    @GameTest(template = "empty24")
    public static void pathSignalsGiveSeparatePlatforms(GameTestHelper h) {
        buildPlatforms(h);
        var level = h.getLevel();
        var paths = RailNetwork.get(level).paths();
        BlockPos sig = h.absolutePos(new BlockPos(4, 1, 4));
        Minecart first = cart(h, 4, 4, 0, 0);
        Minecart second = cart(h, 4, 2, 0, 0);
        schedule(first, "Platform*");
        schedule(second, "Platform*");
        h.assertTrue(paths.tryReserve(level, first, sig, Direction.SOUTH) != null, "first train got no path");
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(4, 1, 6))) != null, "junction block not reserved");
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(4, 1, 18))) != null, "path does not reach the platform's exit signal");
        h.assertTrue(paths.tryReserve(level, second, sig, Direction.SOUTH) == null, "second train got a path through the reserved junction");
        // the first train moves onto its platform: the blocks behind it are given back
        first.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 12))));
        paths.tick(level);
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(4, 1, 6))) == null, "junction block not given back after the train passed");
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(4, 1, 15))) != null, "blocks ahead of the train were given back");
        h.assertTrue(paths.tryReserve(level, second, sig, Direction.SOUTH) != null, "second train got no path to the free platform");
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(11, 1, 12))) != null, "second train was not sent to the other platform");
        h.succeed();
    }

    /** A moving cart waits at a red path signal while its path is blocked, and goes when the block clears. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void pathSignalHoldsAndReleases(GameTestHelper h) {
        floor(h);
        line(h, 4, 1, 4, 22);
        for (int z = 2; z <= 6; z++) {
            h.setBlock(new BlockPos(4, 0, z), Blocks.REDSTONE_BLOCK);
            set(h, 4, z, Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, RailShape.NORTH_SOUTH).setValue(PoweredRailBlock.POWERED, true));
        }
        set(h, 4, 8, signal(Direction.SOUTH, SignalType.PATH));
        RailNetwork.get(h.getLevel()).invalidate();
        Minecart blocker = cart(h, 4, 15, 0, 0);
        Minecart cart = cart(h, 4, 2, 0, 0.4);
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        h.startSequence()
            .thenWaitUntil(() -> {
                h.assertTrue(Math.abs(cart.getZ() - origin.getZ() - 8.5) < 0.05, "cart not held at the path signal, z=" + (cart.getZ() - origin.getZ()));
                h.assertBlockProperty(new BlockPos(4, 1, 8), SignalRailBlock.RED, true);
            })
            .thenIdle(20)
            .thenExecute(() -> {
                h.assertTrue(Math.abs(cart.getZ() - origin.getZ() - 8.5) < 0.05, "cart left a red path signal");
                blocker.discard();
            })
            .thenWaitUntil(() -> h.assertTrue(cart.getZ() - origin.getZ() > 10, "cart not released once its path was free"))
            .thenSucceed();
    }

    /** One-way path signals cannot be passed from behind (routing and reservation); ordinary path signals can. */
    @GameTest(template = "empty24")
    public static void pathSignalBackSides(GameTestHelper h) {
        BlockState path = signal(Direction.SOUTH, SignalType.PATH);
        BlockState oneway = signal(Direction.SOUTH, SignalType.PATH_ONEWAY);
        BlockState block = signal(Direction.SOUTH, SignalType.BLOCK);
        h.assertTrue(SignalRailBlock.routable(path, Direction.NORTH), "a path signal must be passable from behind");
        h.assertFalse(SignalRailBlock.routable(oneway, Direction.NORTH), "a one-way path signal must not be passable from behind");
        h.assertFalse(SignalRailBlock.routable(block, Direction.NORTH), "a one-way block signal must not be passable from behind");
        h.assertTrue(SignalRailBlock.routable(block.setValue(SignalRailBlock.BOTH, true), Direction.NORTH), "a two-way block signal must be passable both ways");
        // a path reserved through the back of a path signal, but not a one-way one
        floor(h);
        line(h, 4, 1, 4, 22);
        set(h, 4, 4, signal(Direction.SOUTH, SignalType.PATH));
        set(h, 4, 10, signal(Direction.NORTH, SignalType.PATH));       // passed from behind
        set(h, 4, 16, signal(Direction.SOUTH, SignalType.PATH));
        RailNetwork.get(h.getLevel()).invalidate();
        var paths = RailNetwork.get(h.getLevel()).paths();
        Minecart c = cart(h, 4, 4, 0, 0);
        h.assertTrue(paths.tryReserve(h.getLevel(), c, h.absolutePos(new BlockPos(4, 1, 4)), Direction.SOUTH) != null, "no path through the back of a path signal");
        h.assertTrue(paths.owner(h.absolutePos(new BlockPos(4, 1, 16))) != null, "path should end at the next signal facing the train");
        paths.releaseTrain(dev.travelboy.travelersrailways.train.Trains.trainId(c));
        set(h, 4, 10, signal(Direction.NORTH, SignalType.PATH_ONEWAY));
        RailNetwork.get(h.getLevel()).invalidate();
        h.assertTrue(paths.tryReserve(h.getLevel(), c, h.absolutePos(new BlockPos(4, 1, 4)), Direction.SOUTH) == null, "path went through the back of a one-way path signal");
        h.succeed();
    }

    /**
     * Entry signal before a junction to two platforms, each ending in an exit signal. The entry is red only when
     * no exit signal is clear; a train in the section between them also makes it red.
     */
    @GameTest(template = "empty24")
    public static void preSignalsReadExits(GameTestHelper h) {
        floor(h);
        line(h, 4, 1, 4, 22);
        set(h, 4, 4, signal(Direction.SOUTH, SignalType.ENTRY));
        set(h, 4, 6, ModBlocks.JUNCTION_RAIL.get().defaultBlockState());
        line(h, 5, 6, 10, 6);
        rail(h, 11, 6, RailShape.SOUTH_WEST);
        line(h, 11, 7, 11, 22);
        set(h, 4, 12, signal(Direction.SOUTH, SignalType.EXIT));
        set(h, 11, 12, signal(Direction.SOUTH, SignalType.EXIT));
        RailNetwork.get(h.getLevel()).invalidate();
        var level = h.getLevel();
        BlockPos entryPos = h.absolutePos(new BlockPos(4, 1, 4));
        java.util.function.Supplier<Boolean> entryClear = () -> {
            RailNetwork.get(level).invalidate();
            return dev.travelboy.travelersrailways.block.SignalBlockEntityAccess.blockClear(level, entryPos, level.getBlockState(entryPos), Direction.SOUTH);
        };
        h.assertTrue(entryClear.get(), "entry should be clear with both exits clear");
        Minecart a = cart(h, 4, 17, 0, 0);     // beyond exit A
        h.assertTrue(entryClear.get(), "entry should be clear while exit B is clear");
        Minecart b = cart(h, 11, 17, 0, 0);    // beyond exit B
        h.assertFalse(entryClear.get(), "entry should be red when every exit is red");
        b.discard();
        h.assertTrue(entryClear.get(), "entry should clear again when exit B clears");
        Minecart throat = cart(h, 8, 6, 0, 0); // in the entry's own section
        h.assertFalse(entryClear.get(), "entry should be red while its own section is occupied");
        throat.discard();
        a.discard();
        // a combo in front of the entry passes the green on
        set(h, 4, 2, signal(Direction.SOUTH, SignalType.COMBO));
        set(h, 4, 4, signal(Direction.SOUTH, SignalType.COMBO));
        BlockPos comboPos = h.absolutePos(new BlockPos(4, 1, 2));
        RailNetwork.get(level).invalidate();
        h.assertTrue(dev.travelboy.travelersrailways.block.SignalBlockEntityAccess.blockClear(level, comboPos, level.getBlockState(comboPos), Direction.SOUTH),
            "combo chain should be clear");
        cart(h, 4, 17, 0, 0);
        cart(h, 11, 17, 0, 0);
        RailNetwork.get(level).invalidate();
        h.assertFalse(dev.travelboy.travelersrailways.block.SignalBlockEntityAccess.blockClear(level, comboPos, level.getBlockState(comboPos), Direction.SOUTH),
            "combo chain should turn red when every exit at the end is red");
        h.succeed();
    }

    /** With block signals, a train for "Platform*" picks the free platform when the shortest one is busy. */
    @GameTest(template = "empty24")
    public static void routingPrefersFreePlatform(GameTestHelper h) {
        buildPlatforms(h);
        var level = h.getLevel();
        BlockPos junction = h.absolutePos(new BlockPos(4, 1, 6));
        java.util.List<Direction> exits = java.util.List.of(Direction.SOUTH, Direction.EAST);
        java.util.UUID train = java.util.UUID.randomUUID();
        var net = RailNetwork.get(level);
        Direction free = dev.travelboy.travelersrailways.rail.JunctionRoutingAccess.choose(level, net, junction, Direction.NORTH, "Platform*", exits, train);
        h.assertTrue(free == Direction.SOUTH, "shortest platform should be chosen when free, got " + free);
        // a train waiting at platform A
        Minecart waiting = cart(h, 4, 14, 0, 0);
        TrainState.apply(waiting, new Schedule(List.of(new ScheduleEntry("Platform A", List.of(new dev.travelboy.travelersrailways.schedule.WaitCondition(
            dev.travelboy.travelersrailways.schedule.ConditionType.REDSTONE_ON, 0, "")))), true));
        ((StationBlockEntity) h.getBlockEntity(new BlockPos(4, 1, 14))).onCartPass(level, waiting);
        Direction other = dev.travelboy.travelersrailways.rail.JunctionRoutingAccess.choose(level, net, junction, Direction.NORTH, "Platform*", exits, train);
        h.assertTrue(other == Direction.EAST, "busy platform A should send the train to platform B, got " + other);
        h.succeed();
    }

    /** A train waiting on the signal at the far end of a block still occupies that block. */
    @GameTest(template = "empty24")
    public static void trainWaitingAtFarSignalOccupiesBlock(GameTestHelper h) {
        floor(h);
        line(h, 4, 1, 4, 22);
        set(h, 4, 4, signal(Direction.SOUTH, SignalType.BLOCK));
        set(h, 4, 12, signal(Direction.SOUTH, SignalType.PATH));
        RailNetwork.get(h.getLevel()).invalidate();
        var level = h.getLevel();
        BlockPos sig = h.absolutePos(new BlockPos(4, 1, 4));
        h.assertTrue(dev.travelboy.travelersrailways.block.SignalBlockEntityAccess.blockClear(level, sig, level.getBlockState(sig), Direction.SOUTH),
            "block should be clear while empty");
        cart(h, 4, 12, 0, 0);
        h.assertFalse(dev.travelboy.travelersrailways.block.SignalBlockEntityAccess.blockClear(level, sig, level.getBlockState(sig), Direction.SOUTH),
            "a train standing on the far signal must keep the block occupied");
        h.succeed();
    }
}
