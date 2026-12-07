package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.api.TravelersRailwaysAPI;
import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.init.ModBlocks;
import dev.travelboy.travelersrailways.init.ModItems;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.schedule.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Dev-only tests (not part of the mod jar). Track layouts are built in code on a stone floor at y=0, rails at y=1. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class RailGameTests {

    // ------------------------------------------------------------------ layout helpers

    /** Places rails, then sets every rail to its exact shape without letting vanilla reshape it. */
    private static final class Layout {
        final GameTestHelper h;
        final List<BlockPos> pos = new ArrayList<>();
        final List<BlockState> states = new ArrayList<>();

        Layout(GameTestHelper h) {
            this.h = h;
            for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }

        Layout rail(int x, int z, RailShape shape) {
            return add(x, z, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
        }

        Layout line(int x1, int z1, int x2, int z2) {
            RailShape s = x1 == x2 ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) rail(x, z, s);
            return this;
        }

        Layout powered(int x, int z, RailShape shape) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.REDSTONE_BLOCK);
            return add(x, z, Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, shape).setValue(PoweredRailBlock.POWERED, true));
        }

        Layout junction(int x, int z) {
            return add(x, z, ModBlocks.JUNCTION_RAIL.get().defaultBlockState());
        }

        Layout station(int x, int z, RailShape shape, String name) {
            add(x, z, ModBlocks.STATION_RAIL.get().defaultBlockState().setValue(StationRailBlock.SHAPE, shape)
                .setValue(StationRailBlock.SIGN, shape == RailShape.NORTH_SOUTH ? Direction.EAST : Direction.SOUTH));
            names.add(new Object[]{new BlockPos(x, 1, z), name});
            return this;
        }

        final List<Object[]> names = new ArrayList<>();

        Layout signal(int x, int z, Direction facing) {
            return signal(x, z, facing, dev.travelboy.travelersrailways.block.SignalType.BLOCK);
        }

        Layout signal(int x, int z, Direction facing, dev.travelboy.travelersrailways.block.SignalType type) {
            return add(x, z, ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, facing)
                .setValue(SignalRailBlock.TYPE, type)
                .setValue(SignalRailBlock.SHAPE, facing.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH)
                .setValue(SignalRailBlock.SIGN, facing.getClockWise()));
        }

        Layout add(int x, int z, BlockState s) {
            BlockPos p = new BlockPos(x, 1, z);
            int i = pos.indexOf(p);
            if (i >= 0) {
                states.set(i, s);
            } else {
                pos.add(p);
                states.add(s);
            }
            return this;
        }

        void build() {
            CurveGameTests.clearArea(h);
            for (int i = 0; i < pos.size(); i++) h.setBlock(pos.get(i), states.get(i));
            for (int i = 0; i < pos.size(); i++) h.getLevel().setBlock(h.absolutePos(pos.get(i)), states.get(i), 2);
            for (Object[] n : names) {
                StationBlockEntity be = (StationBlockEntity) h.getBlockEntity((BlockPos) n[0]);
                be.setStationName((String) n[1]);
            }
            RailNetwork.get(h.getLevel()).invalidate();
        }
    }

    private static Schedule schedule(String... stopsAndSeconds) {
        List<ScheduleEntry> entries = new ArrayList<>();
        for (int i = 0; i < stopsAndSeconds.length; i += 2) {
            entries.add(new ScheduleEntry(stopsAndSeconds[i], List.of(WaitCondition.time(Integer.parseInt(stopsAndSeconds[i + 1]) * 20))));
        }
        return new Schedule(entries, true);
    }

    private static Minecart cart(GameTestHelper h, int x, int z, double vx, double vz) {
        Minecart cart = EntityType.MINECART.create(h.getLevel());
        Vec3 c = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 1, z)));
        cart.setPos(c.x, c.y, c.z);
        cart.setDeltaMovement(vx, 0, vz);
        h.getLevel().addFreshEntity(cart);
        return cart;
    }

    private static double relX(GameTestHelper h, AbstractMinecart c) {
        return c.getX() - h.absolutePos(BlockPos.ZERO).getX();
    }

    private static double relZ(GameTestHelper h, AbstractMinecart c) {
        return c.getZ() - h.absolutePos(BlockPos.ZERO).getZ();
    }

    // ------------------------------------------------------------------ pure data

    @GameTest(template = "empty24")
    public static void scheduleRoundTrip(GameTestHelper h) {
        Schedule s = new Schedule(List.of(
            new ScheduleEntry("Mine*", List.of(new WaitCondition(ConditionType.CARGO_FULL, 0, ""), WaitCondition.time(60))),
            new ScheduleEntry("Smeltery", List.of(new WaitCondition(ConditionType.STATION_FREE, 0, "Depot"), new WaitCondition(ConditionType.CUSTOM, 0, "my_check")))), false);
        h.assertTrue(Schedule.load(s.save()).equals(s), "NBT round trip changed the schedule");
        h.assertTrue(Schedule.fromJson(s.toJson()).equals(s), "JSON round trip changed the schedule");
        Schedule fromScript = TravelersRailwaysAPI.parseSchedule(List.of(java.util.Map.of("station", "A", "conditions", List.of(java.util.Map.of("type", "time", "seconds", 2)))));
        h.assertTrue(fromScript.entries().get(0).conditions().get(0).ticks() == 40, "script schedule seconds not converted");
        h.assertTrue(StationNames.matches("Mine*", "mine north"), "wildcard should match");
        h.assertTrue(StationNames.matches("*", "Anything"), "* should match all");
        h.assertFalse(StationNames.matches("Mine", "Mine 2"), "exact name should not match a longer one");
        ItemStack item = TravelersRailwaysAPI.scheduleItem(s);
        h.assertTrue(item.is(ModItems.SCHEDULE.get()) && ScheduleItem.get(item).equals(s), "schedule item lost its schedule");
        h.succeed();
    }

    @GameTest(template = "empty24")
    public static void dataFilesLoad(GameTestHelper h) {
        var server = h.getLevel().getServer();
        for (String r : new String[]{"station_sign", "junction_sign", "signal_sign", "schedule"}) {
            h.assertTrue(server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("travelersrailways", r)).isPresent(), "recipe missing: " + r);
        }
        for (String b : new String[]{"station_rail", "junction_rail", "signal_rail"}) {
            LootTable t = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("travelersrailways", "blocks/" + b)));
            h.assertTrue(t != LootTable.EMPTY, "loot table missing: " + b);
        }
        h.assertTrue(ModBlocks.JUNCTION_RAIL.get().defaultBlockState().is(BlockTags.RAILS), "junction not in #rails (carts could not be placed on it)");
        h.assertTrue(ModBlocks.STATION_RAIL.get().defaultBlockState().is(BlockTags.RAILS), "station not in #rails");
        h.assertTrue(ModBlocks.SIGNAL_RAIL.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), "signal not mineable");
        h.succeed();
    }

    // ------------------------------------------------------------------ routing

    /** Junction at (4,10): A to the north, B to the east, trains come from the south. */
    private static void buildT(GameTestHelper h) {
        new Layout(h)
            .line(4, 2, 4, 9).station(4, 4, RailShape.NORTH_SOUTH, "Alpha")
            .junction(4, 10)
            .line(5, 10, 14, 10).station(9, 10, RailShape.EAST_WEST, "Bravo")
            .line(4, 11, 4, 20)
            .build();
    }

    @GameTest(template = "empty24")
    public static void routeToBranch(GameTestHelper h) {
        buildT(h);
        RailNetwork net = RailNetwork.get(h.getLevel());
        BlockPos j = h.absolutePos(new BlockPos(4, 1, 10));
        h.assertTrue(net.route(j, Direction.SOUTH, "Bravo").equals(Optional.of(Direction.EAST)), "Bravo should be east, got " + net.route(j, Direction.SOUTH, "Bravo"));
        h.assertTrue(net.route(j, Direction.SOUTH, "alpha").equals(Optional.of(Direction.NORTH)), "alpha should be north (case-insensitive)");
        h.assertTrue(net.route(j, Direction.SOUTH, "Nowhere").isEmpty(), "unknown station should have no route");
        h.assertTrue(net.route(j, Direction.SOUTH, "*").equals(Optional.of(Direction.EAST)), "* should pick the nearest station (Bravo)");
        h.succeed();
    }

    /** Two ways from J1 to J2: direct (x=2) and a detour (x=9). Station "Target" after J2. */
    private static Layout buildTwoWays(GameTestHelper h) {
        return new Layout(h)
            .line(2, 0, 2, 1).junction(2, 2)
            .line(2, 3, 2, 13)
            .line(3, 2, 8, 2).rail(9, 2, RailShape.SOUTH_WEST).line(9, 3, 9, 13).rail(9, 14, RailShape.NORTH_WEST).line(3, 14, 8, 14)
            .junction(2, 14)
            .line(2, 15, 2, 20).station(2, 18, RailShape.NORTH_SOUTH, "Target");
    }

    @GameTest(template = "empty24")
    public static void routeShortestAndRebuilds(GameTestHelper h) {
        buildTwoWays(h).build();
        RailNetwork net = RailNetwork.get(h.getLevel());
        BlockPos j1 = h.absolutePos(new BlockPos(2, 1, 2));
        h.assertTrue(net.route(j1, Direction.NORTH, "Target").equals(Optional.of(Direction.SOUTH)), "direct way should win, got " + net.route(j1, Direction.NORTH, "Target"));
        // break the direct way: the network must notice and use the detour
        h.destroyBlock(new BlockPos(2, 1, 8));
        h.assertTrue(net.route(j1, Direction.NORTH, "Target").equals(Optional.of(Direction.EAST)), "detour expected after breaking the direct way, got " + net.route(j1, Direction.NORTH, "Target"));
        h.succeed();
    }

    /** A one-way signal facing against the direct way closes it for routing: the detour must be used. */
    @GameTest(template = "empty24")
    public static void routeRespectsOneWaySignals(GameTestHelper h) {
        buildTwoWays(h).signal(2, 8, Direction.NORTH).build();
        RailNetwork net = RailNetwork.get(h.getLevel());
        BlockPos j1 = h.absolutePos(new BlockPos(2, 1, 2));
        h.assertTrue(net.route(j1, Direction.NORTH, "Target").equals(Optional.of(Direction.EAST)),
            "train routed against a one-way signal, got " + net.route(j1, Direction.NORTH, "Target"));
        h.succeed();
    }

    @GameTest(template = "empty24")
    public static void sectionEndsAtSignals(GameTestHelper h) {
        buildTwoWays(h).signal(2, 4, Direction.SOUTH).signal(2, 16, Direction.SOUTH).build();
        RailNetwork net = RailNetwork.get(h.getLevel());
        RailNetwork.Section s = net.section(h.absolutePos(new BlockPos(2, 1, 4)), Direction.SOUTH);
        h.assertTrue(s.contains(h.absolutePos(new BlockPos(2, 1, 10))), "rail after signal missing from section");
        h.assertTrue(s.contains(h.absolutePos(new BlockPos(9, 1, 8))), "detour (reached through the junction) missing from section");
        h.assertTrue(s.contains(h.absolutePos(new BlockPos(2, 1, 2))), "junction J1 behind the detour missing from section");
        h.assertFalse(s.contains(h.absolutePos(new BlockPos(2, 1, 4))), "signal itself must not be in the section");
        h.assertFalse(s.contains(h.absolutePos(new BlockPos(2, 1, 18))), "rail past the next signal must not be in the section");
        h.succeed();
    }

    // ------------------------------------------------------------------ carts

    /** A scheduled cart from the south is switched east at the junction, stops at Bravo, waits 2 s and leaves. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void cartRoutesStopsAndDeparts(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 2, 4, 9).station(4, 4, RailShape.NORTH_SOUTH, "Alpha")
            .junction(4, 10)
            .line(5, 10, 14, 10).powered(6, 10, RailShape.EAST_WEST).station(9, 10, RailShape.EAST_WEST, "Bravo")
            .line(4, 11, 4, 20);
        for (int z = 13; z <= 18; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        Minecart cart = cart(h, 4, 18, 0, -0.4);
        TrainState.apply(cart, schedule("Bravo", "2", "Alpha", "1"));
        BlockPos bravo = new BlockPos(9, 1, 10);
        long[] arrived = {-1};
        h.onEachTick(() -> {
            StationBlockEntity be = (StationBlockEntity) h.getBlockEntity(bravo);
            if (arrived[0] < 0 && be.isHolding()) {
                arrived[0] = h.getTick();
                h.assertTrue(Math.abs(relX(h, cart) - 9.5) < 0.05 && Math.abs(relZ(h, cart) - 10.5) < 0.05, "cart not centred on the station");
                h.assertTrue(cart.getDeltaMovement().horizontalDistance() < 1e-6, "held cart still moving");
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(arrived[0] >= 0, "cart has not arrived at Bravo");
            h.assertTrue(h.getTick() - arrived[0] >= 40, "still waiting");
            StationBlockEntity be = (StationBlockEntity) h.getBlockEntity(bravo);
            h.assertFalse(be.isHolding(), "station still holds the cart after its wait time");
            h.assertTrue(relX(h, cart) > 10.0, "cart did not leave eastwards, x=" + relX(h, cart));
            TrainState st = TrainState.get(cart);
            h.assertTrue(st != null && "Alpha".equals(st.current().station()), "schedule did not advance to Alpha");
        });
    }

    /** A cart without a schedule goes straight through an unpowered junction. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void unscheduledCartGoesStraight(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 2, 4, 9).junction(4, 10).line(5, 10, 14, 10).line(4, 11, 4, 20);
        for (int z = 13; z <= 18; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        Minecart cart = cart(h, 4, 18, 0, -0.4);
        h.succeedWhen(() -> h.assertTrue(relZ(h, cart) < 8.0 && Math.abs(relX(h, cart) - 4.5) < 0.1, "cart did not go straight north"));
    }

    /** A cart waits at a red signal while another cart stands in the section, and goes once it is gone. */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void signalHoldsUntilSectionFree(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 1, 4, 22).signal(4, 8, Direction.SOUTH);
        for (int z = 2; z <= 6; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        Minecart blocker = cart(h, 4, 15, 0, 0);
        Minecart cart = cart(h, 4, 2, 0, 0.4);
        BlockPos signal = new BlockPos(4, 1, 8);
        h.startSequence()
            .thenWaitUntil(() -> {
                h.assertTrue(Math.abs(relZ(h, cart) - 8.5) < 0.05, "cart not held on the signal, z=" + relZ(h, cart));
                h.assertBlockProperty(signal, SignalRailBlock.RED, true);
            })
            .thenIdle(30)
            .thenExecute(() -> {
                h.assertTrue(Math.abs(relZ(h, cart) - 8.5) < 0.05, "cart left a red signal");
                blocker.discard();
            })
            .thenWaitUntil(() -> h.assertTrue(relZ(h, cart) > 9.5, "cart not released after the section cleared"))
            .thenSucceed();
    }

    /** Carts going against the signal's arrow pass without stopping. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void signalIgnoresOppositeDirection(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 1, 4, 22).signal(4, 8, Direction.SOUTH);
        for (int z = 12; z <= 16; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        cart(h, 4, 3, 0, 0); // standing north of the signal, i.e. in the section a north-bound cart enters
        Minecart cart = cart(h, 4, 16, 0, -0.4);
        h.succeedWhen(() -> h.assertTrue(relZ(h, cart) < 7.5, "north-bound cart was stopped by a south-facing signal"));
    }

    /** Station comparator output and the custom-condition fallback. */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void stationComparatorAndConditions(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 1, 4, 22).station(4, 12, RailShape.NORTH_SOUTH, "Depot");
        for (int z = 2; z <= 6; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        Minecart cart = cart(h, 4, 2, 0, 0.4);
        Schedule s = new Schedule(List.of(new ScheduleEntry("Depot", List.of(new WaitCondition(ConditionType.REDSTONE_ON, 0, "")))), true);
        TrainState.apply(cart, s);
        BlockPos station = new BlockPos(4, 1, 12);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(((StationBlockEntity) h.getBlockEntity(station)).isHolding(), "not holding"))
            .thenIdle(20)
            .thenExecute(() -> {
                h.assertTrue(((StationBlockEntity) h.getBlockEntity(station)).comparatorOutput() >= 1, "comparator should be >= 1 while a train waits");
                h.assertBlockProperty(station, StationRailBlock.OCCUPIED, true);
                h.setBlock(new BlockPos(5, 1, 12), Blocks.REDSTONE_BLOCK);
            })
            .thenWaitUntil(() -> h.assertTrue(relZ(h, cart) > 13.0, "cart did not leave when the station got a redstone signal"))
            .thenExecute(() -> h.assertBlockProperty(station, StationRailBlock.OCCUPIED, false))
            .thenSucceed();
    }

    /** Followers of a train take the same exit as the first car even after its target changes. */
    @GameTest(template = "empty24")
    public static void junctionMemoryPerTrain(GameTestHelper h) {
        buildT(h);
        RailNetwork net = RailNetwork.get(h.getLevel());
        BlockPos j = h.absolutePos(new BlockPos(4, 1, 10));
        Minecart a = cart(h, 4, 18, 0, 0);
        Minecart b = cart(h, 4, 19, 0, 0);
        java.util.UUID train = java.util.UUID.randomUUID();
        long now = h.getLevel().getGameTime();
        h.assertTrue(net.trainDecision(train, a, j, Direction.SOUTH, now) == null, "no decision expected yet");
        net.rememberTrain(train, a, j, Direction.SOUTH, Direction.EAST, now);
        h.assertTrue(net.trainDecision(train, b, j, Direction.SOUTH, now) == Direction.EAST, "follower should reuse the head's exit");
        h.assertTrue(net.trainDecision(train, a, j, Direction.SOUTH, now + 100) == null, "the head coming round again must decide anew");
        h.assertTrue(JunctionRoutingAccess.defaultExit(Direction.SOUTH, List.of(Direction.NORTH, Direction.EAST), false) == Direction.NORTH, "default should be straight on");
        h.assertTrue(JunctionRoutingAccess.defaultExit(Direction.SOUTH, List.of(Direction.NORTH, Direction.EAST), true) == Direction.EAST, "powered junction should turn");
        h.succeed();
    }

    private static net.minecraft.world.InteractionResult useSign(GameTestHelper h, net.minecraft.world.item.Item item, BlockPos rel, double dx, double dz) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockPos abs = h.absolutePos(rel);
        Vec3 hit = new Vec3(abs.getX() + 0.5 + dx, abs.getY() + 0.1, abs.getZ() + 0.5 + dz);
        var ctx = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(hit, Direction.UP, abs, false));
        return item.useOn(ctx);
    }

    /** A sign item turns a plain rail into a sign rail on the clicked edge; sneak-using with an empty hand turns it back. */
    @GameTest(template = "empty24")
    public static void signItemsConvertRails(GameTestHelper h) {
        new Layout(h).line(4, 2, 4, 10).line(10, 5, 16, 5).build();
        useSign(h, ModItems.STATION_SIGN.get(), new BlockPos(4, 1, 5), -0.3, 0);
        h.assertBlockProperty(new BlockPos(4, 1, 5), StationRailBlock.SIGN, Direction.WEST);
        h.assertBlockProperty(new BlockPos(4, 1, 5), StationRailBlock.SHAPE, RailShape.NORTH_SOUTH);
        useSign(h, ModItems.SIGNAL_SIGN.get(), new BlockPos(12, 1, 5), 0, 0.3);
        h.assertBlockProperty(new BlockPos(12, 1, 5), SignalRailBlock.SIGN, Direction.SOUTH);
        h.assertBlockProperty(new BlockPos(12, 1, 5), SignalRailBlock.BOTH, false);
        useSign(h, ModItems.SIGNAL_SIGN.get(), new BlockPos(12, 1, 5), 0, -0.3);
        h.assertBlockProperty(new BlockPos(12, 1, 5), SignalRailBlock.BOTH, true);
        useSign(h, ModItems.JUNCTION_SIGN.get(), new BlockPos(4, 1, 8), 0.3, 0);
        h.assertBlockPresent(ModBlocks.JUNCTION_RAIL.get(), new BlockPos(4, 1, 8));
        // a curved rail can't take a station sign
        h.setBlock(new BlockPos(20, 1, 20), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.SOUTH_EAST));
        h.assertTrue(useSign(h, ModItems.STATION_SIGN.get(), new BlockPos(20, 1, 20), 0.3, 0) == net.minecraft.world.InteractionResult.FAIL,
            "station sign accepted on a curve");
        // taking the station sign off leaves a plain rail of the same shape
        BlockPos st = h.absolutePos(new BlockPos(4, 1, 5));
        dev.travelboy.travelersrailways.block.RailSigns.removeSign(h.getLevel(), st, RailShape.NORTH_SOUTH, new ItemStack(ModItems.STATION_SIGN.get()), null);
        h.assertBlockState(new BlockPos(4, 1, 5), s -> s.is(Blocks.RAIL) && s.getValue(RailBlock.SHAPE) == RailShape.NORTH_SOUTH, () -> "sign not removed");
        h.succeed();
    }

    /** A two-way signal holds carts from both directions while its sections are occupied. */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void twoWaySignalHoldsBothWays(GameTestHelper h) {
        Layout l = new Layout(h);
        l.line(4, 1, 4, 22);
        l.add(4, 11, ModBlocks.SIGNAL_RAIL.get().defaultBlockState().setValue(SignalRailBlock.FACING, Direction.SOUTH)
            .setValue(SignalRailBlock.SHAPE, RailShape.NORTH_SOUTH).setValue(SignalRailBlock.SIGN, Direction.EAST).setValue(SignalRailBlock.BOTH, true));
        for (int z = 16; z <= 20; z++) l.powered(4, z, RailShape.NORTH_SOUTH);
        l.build();
        cart(h, 4, 3, 0, 0);                 // occupies the section north of the signal
        Minecart cart = cart(h, 4, 20, 0, -0.4); // heading north, against the signal's arrow
        h.succeedWhen(() -> {
            h.assertTrue(Math.abs(relZ(h, cart) - 11.5) < 0.05, "north-bound cart not held by the two-way signal, z=" + relZ(h, cart));
            h.assertBlockProperty(new BlockPos(4, 1, 11), SignalRailBlock.RED, true);
        });
    }

    private static final class JunctionRoutingAccess {
        static Direction defaultExit(Direction entered, List<Direction> exits, boolean powered) {
            BlockState s = ModBlocks.JUNCTION_RAIL.get().defaultBlockState().setValue(JunctionRailBlock.POWERED, powered);
            return dev.travelboy.travelersrailways.rail.JunctionRouting.defaultExit(s, entered, exits);
        }
    }
}
