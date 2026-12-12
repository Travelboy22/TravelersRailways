package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.api.RailTypes;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.stock.FramedRailBlock;
import dev.travelboy.travelersrailways.stock.RailProtection;
import dev.travelboy.travelersrailways.stock.StockRegistry;
import dev.travelboy.travelersrailways.stock.Train;
import dev.travelboy.travelersrailways.stock.TrainAssembly;
import dev.travelboy.travelersrailways.stock.TrainCar;
import dev.travelboy.travelersrailways.stock.TrainControlsBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Dev-only tests for 1.6.1: straight runs as plain rails, curve sections, rail protection and packing trains up. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class TrackPartsGameTests {

    private static void floor(GameTestHelper h) {
        CurveGameTests.clearArea(h);
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) {
            h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            for (int y = 1; y < 5; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        }
    }

    private static int count(GameTestHelper h, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 8, 23).inflate(1)))
            if (e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    /** A straight, level run on solid ground is laid as plain rails; over a gap it stays a curve piece. */
    @GameTest(template = "empty24")
    public static void straightRunIsPlainRails(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        h.setBlock(new BlockPos(2, 1, 5), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 5)), b = h.absolutePos(new BlockPos(12, 1, 5));
        var run = Curves.straightRun(level, a, EndDir.E, b, EndDir.W, RailTypes.RAIL);
        h.assertTrue(run != null && run.size() == 10, "a 10-block straight run should give 10 rails, got " + run);
        Curves.layStraight(level, run, EndDir.E, RailTypes.RAIL);
        for (int x = 3; x <= 12; x++) h.assertBlockPresent(Blocks.RAIL, new BlockPos(x, 1, 5));
        // not in line, or not level: a curve piece as before
        h.assertTrue(Curves.straightRun(level, a, EndDir.E, h.absolutePos(new BlockPos(12, 1, 8)), EndDir.W, RailTypes.RAIL) == null, "an S-bend is not straight");
        h.assertTrue(Curves.straightRun(level, a, EndDir.E, h.absolutePos(new BlockPos(12, 2, 5)), EndDir.W, RailTypes.RAIL) == null, "a slope is not plain rail");
        // over a gap in the floor: plain rails would fall off, so it stays a piece
        h.setBlock(new BlockPos(7, 0, 15), Blocks.AIR);
        h.setBlock(new BlockPos(2, 1, 15), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        h.assertTrue(Curves.straightRun(level, h.absolutePos(new BlockPos(2, 1, 15)), EndDir.E, h.absolutePos(new BlockPos(12, 1, 15)), EndDir.W, RailTypes.RAIL) == null,
            "a run over a gap must stay a curve piece");
        h.succeed();
    }

    /** Breaking one section drops one rail and leaves a gap; mending it uses a rail; breaking every section removes the piece. */
    @GameTest(template = "empty24")
    public static void curveSectionsBreakAndMend(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        TrackAnchorBlockEntity oe = (TrackAnchorBlockEntity) level.getBlockEntity(owner);
        Connection c = oe.connectionTo(other);
        int n = Curves.segments(c, owner);
        h.assertTrue(n >= 10, "a radius-8 quarter curve should have about 12 sections, had " + n);

        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(Curves.breakSection(level, owner, other, 3, player), "breaking a section failed");
        h.assertTrue(count(h, Items.RAIL) == 1, "breaking a section should drop one rail, dropped " + count(h, Items.RAIL));
        Connection broken = oe.connectionTo(other);
        h.assertTrue(broken.hasGap(3) && !broken.intact(), "the section should be a gap");
        h.assertTrue(((TrackAnchorBlockEntity) level.getBlockEntity(other)).connectionTo(owner).hasGap(3), "both ends must know about the gap");
        h.assertTrue(oe.connection(broken.mine()) == null, "a broken piece must not be offered to carts");
        h.assertTrue(Curves.follow(level, pa, EndDir.S) == null, "routing must not follow a broken piece");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 2));
        h.assertTrue(Curves.mendSection(level, owner, other, 3, player, InteractionHand.MAIN_HAND), "mending failed");
        h.assertTrue(oe.connectionTo(other).intact(), "the piece should be whole again");
        h.assertTrue(player.getMainHandItem().getCount() == 1, "mending should use one rail");
        h.assertTrue(Curves.follow(level, pa, EndDir.S) != null, "a mended piece carries trains again");

        // break everything: the piece goes and both ends turn back into plain rails, dropping n rails in all
        for (int i = 0; i < n; i++) Curves.breakSection(level, owner, other, i, player);
        h.assertTrue(count(h, Items.RAIL) == n + 1, "breaking every section should drop one rail each, dropped " + count(h, Items.RAIL));
        h.assertTrue(!(level.getBlockState(pa).getBlock() instanceof TrackAnchorBlock), "the end should be a plain rail again");
        h.succeed();
    }

    /**
     * Splitting a curve at a gap gives each side an end block of its own, starts a new piece from the clicked side,
     * and neither makes nor loses rails. Blocks can't be placed where a curve runs.
     */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveSplitAtGap(GameTestHelper h) {
        splitAtGap(h, true);
    }

    /** The same, clicking the far side of the gap: the new piece starts from the far side's end. */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveSplitAtGapFarSide(GameTestHelper h) {
        splitAtGap(h, false);
    }

    private static void splitAtGap(GameTestHelper h, boolean ownerSide) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        TrackAnchorBlockEntity ea = (TrackAnchorBlockEntity) level.getBlockEntity(pa);
        TrackAnchorBlockEntity eb = (TrackAnchorBlockEntity) level.getBlockEntity(pb);
        Connection whole = ea.connectionTo(pb);
        int n = Curves.segments(whole, pa);
        // the blocks the curve runs through are kept clear; one well away from it is not
        var mid = whole.geometry(pa).pointAt(whole.geometry(pa).length / 2);
        BlockPos onTrack = BlockPos.containing(mid.x, mid.y + 0.05, mid.z);
        h.assertTrue(dev.travelboy.travelersrailways.curve.TrackClearance.trackThrough(level, onTrack), "the middle of the curve should be kept clear");
        h.assertTrue(!dev.travelboy.travelersrailways.curve.TrackClearance.trackThrough(level, h.absolutePos(new BlockPos(20, 1, 2))), "a block away from the curve is free");

        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int gap = n / 2;
        h.assertTrue(Curves.breakSection(level, owner, other, gap, player), "breaking a section failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 10));
        h.assertTrue(Curves.splitAt(level, owner, other, gap, player, InteractionHand.MAIN_HAND, ownerSide), "splitting failed");

        Connection first = ea.anyConnection(EndDir.S);
        h.assertTrue(first != null && !first.other().equals(pb), "the first end should now lead to a new end block");
        BlockPos pc = first.other();
        Connection second = eb.connections().isEmpty() ? null : eb.connections().get(0);
        h.assertTrue(second != null && !second.other().equals(pa), "the far end should lead to a new end block too");
        BlockPos pd = second.other();
        h.assertTrue(!pc.equals(pd), "each side needs an end of its own");
        TrackAnchorBlockEntity ec = (TrackAnchorBlockEntity) level.getBlockEntity(pc), ed = (TrackAnchorBlockEntity) level.getBlockEntity(pd);
        h.assertTrue(ec != null && ec.connections().size() == 1 && ed != null && ed.connections().size() == 1, "both new ends should be loose ends");
        // a cut end has no rail of its own: minecarts must not take it for one
        h.assertTrue(level.getBlockState(pc).getBlock() instanceof dev.travelboy.travelersrailways.block.TrackJointBlock
            && !level.getBlockState(pc).is(net.minecraft.tags.BlockTags.RAILS), "a cut end should be a joint block, not a rail");
        int kept = Curves.railsLeft(first, pa) + Curves.railsLeft(second, pb) + player.getMainHandItem().getCount() + count(h, Items.RAIL);
        h.assertTrue(kept == n + 10, "rails should be neither made nor lost by splitting: " + kept + " vs " + (n + 10));
        // both sides keep exactly the shape they had
        var old = whole.geometry(pa);
        for (Connection side : new Connection[] {first, second}) {
            BlockPos from = side == first ? pa : pb;
            var sg = side.geometry(from);
            for (double s = 0; s <= sg.length; s += 0.25) {
                var p = sg.pointAt(s);
                double best = Double.MAX_VALUE;
                for (double t = 0; t <= old.length; t += 0.02) best = Math.min(best, old.pointAt(t).distanceTo(p));
                h.assertTrue(best < 0.02, "a side moved off the old track by " + best);
            }
        }

        var start = dev.travelboy.travelersrailways.curve.CurvePlacement.selection(player.getMainHandItem());
        // the clicked side: pa's side if that is the owner's
        BlockPos clicked = (owner.equals(pa) == ownerSide) ? pc : pd, unclicked = clicked == pc ? pd : pc;
        h.assertTrue(start != null && start.pos().equals(clicked), "a new piece should be started from the clicked side's end");
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurvePlacement.startFrom(level, unclicked, player) != null, "the other side's end can start a piece too");
        // a new piece from the clicked end starts exactly there, carrying straight on
        Connection kept1 = clicked == pc ? ec.connections().get(0) : ed.connections().get(0);
        var keptG = kept1.geometry(clicked);
        BlockPos target = clicked.offset(start.dir().vec().x >= 0 ? 6 : -6, 0, start.dir().vec().z >= 0 ? 6 : -6);
        EndDir td = start.dir().opposite();
        var target2 = dev.travelboy.travelersrailways.curve.CurvePlacement.planTo(level, player, start, new dev.travelboy.travelersrailways.curve.CurvePlacement.End(target, td));
        var ng = target2.geometry();
        h.assertTrue(ng.p0.distanceTo(keptG.p0) < 1.0E-6, "the new piece should start exactly at the cut");
        var t0 = ng.tangentAt(0.01);
        var tk = keptG.tangentAt(0.01).scale(-1);
        h.assertTrue(new net.minecraft.world.phys.Vec3(t0.x, 0, t0.z).normalize().dot(new net.minecraft.world.phys.Vec3(tk.x, 0, tk.z).normalize()) > 0.999,
            "the new piece should carry straight on from the cut");
        h.succeed();
    }

    /**
     * The two halves of a curve split at a gap can be joined again (right-click the gap holding rails): the new piece
     * follows the old track, and the track runs through from end to end once more.
     */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveRejoinAfterSplit(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(12, 1, 12);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        Connection whole = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        var old = whole.geometry(owner);
        int n = Curves.segments(whole, owner), gap = n / 2;
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(Curves.breakSection(level, owner, other, gap, player), "breaking a section failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 10));
        h.assertTrue(Curves.splitAt(level, owner, other, gap, player, InteractionHand.MAIN_HAND, true), "splitting failed");
        dev.travelboy.travelersrailways.curve.CurvePlacement.cancel(player, player.getMainHandItem());
        h.assertTrue(Curves.follow(level, pa, EndDir.S) == null, "split: the track should stop at the gap");

        double[] r = Curves.sectionRange(owner, whole, gap);
        var click = old.pointAt((r[0] + r[1]) / 2);
        Curves.Join join = Curves.joinNear(level, click, RailTypes.RAIL);
        h.assertTrue(join != null, "the two cut ends should be found from the gap");
        // aiming a new curve near a cut end picks that end
        h.assertTrue(Curves.looseEndNear(level, old.pointAt(r[0]), 1.5, null) != null, "a cut end should be found near it");
        int before = player.getInventory().countItem(Items.RAIL);
        h.assertTrue(Curves.join(level, join, player, RailTypes.RAIL), "joining failed");
        h.assertTrue(player.getInventory().countItem(Items.RAIL) < before, "joining should use rails");
        // the track runs through again, along the old line
        var through = Curves.follow(level, pa, EndDir.S);
        h.assertTrue(through != null && through.end().equals(pb), "joined: the track should run from end to end");
        h.assertTrue(Math.abs(through.length() - old.length) < 0.1, "joined: the track should be as long as before, " + through.length() + " vs " + old.length);
        for (var key : through.pieces()) {
            BlockPos from = BlockPos.of(key.a());
            Connection c = ((TrackAnchorBlockEntity) level.getBlockEntity(from)).connectionTo(BlockPos.of(key.b()));
            var g = c.geometry(from);
            for (double s = 0; s <= g.length; s += 0.25) {
                var p = g.pointAt(s);
                double best = Double.MAX_VALUE;
                for (double t = 0; t <= old.length; t += 0.02) best = Math.min(best, old.pointAt(t).distanceTo(p));
                h.assertTrue(best < 0.05, "joined track strays from the old line by " + best);
            }
        }
        h.succeed();
    }

    /**
     * Laying a curve towards an existing loose end, aiming a block off it, still ends on that end (no second end
     * block beside it); and a new end can't be put where another curve's track runs.
     */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveSnapsToNearbyEnd(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        // an existing curve whose far end (10,1,10) is loose, facing east
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        // a straight rail further east to lay from, facing west towards that end
        BlockPos rs = new BlockPos(18, 1, 10);
        h.setBlock(rs, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        var start = new dev.travelboy.travelersrailways.curve.CurvePlacement.End(h.absolutePos(rs), EndDir.W);
        // aim at the ground a block short of the loose end
        var aim = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(11, 1, 10))).add(0, -0.5, 0);
        var near = Curves.endNear(level, aim, start, RailTypes.RAIL);
        h.assertTrue(near != null && near.pos().equals(h.absolutePos(rb)), "aiming beside the loose end should pick it, got " + near);
        // the middle of the curve can't take a new end block
        Connection c = ((TrackAnchorBlockEntity) level.getBlockEntity(h.absolutePos(ra))).anyConnection(EndDir.S);
        var mid = c.geometry(h.absolutePos(ra)).pointAt(c.geometry(h.absolutePos(ra)).length / 2);
        BlockPos inCurve = BlockPos.containing(mid.x, mid.y + 0.05, mid.z);
        h.assertTrue(!Curves.canAnchor(level, inCurve, EndDir.N), "a new end can't go where a curve runs");
        h.succeed();
    }

    /** Broken-out sections leave their blocks free: a block or rail can go in a gap. */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveGapIsFree(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        Connection whole = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(whole, owner);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(Curves.breakSection(level, owner, other, n / 2, player), "breaking a section failed");
        h.assertTrue(Curves.breakSection(level, owner, other, n / 2 - 1, player), "breaking a second section failed");
        double[] r = Curves.sectionRange(owner, whole, n / 2);
        var mid = whole.geometry(owner).pointAt(r[0]);
        BlockPos inGap = BlockPos.containing(mid.x, mid.y + 0.05, mid.z);
        h.assertTrue(!dev.travelboy.travelersrailways.curve.TrackClearance.trackThrough(level, inGap), "a broken-out stretch should leave its blocks free");
        h.succeed();
    }

    /** Sneak-clicking any one broken-out section of a curve, tight or wide, splits it there: never "no room". */
    @GameTest(template = "empty24", timeoutTicks = 100)
    public static void curveSplitAtEveryGap(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        List<String> failed = new java.util.ArrayList<>();
        int tried = 0;
        for (int far : new int[] {10, 16}) {
            BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(far, 1, far);
            BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
            BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
            for (int i = 0; ; i++) {
                for (int x = 0; x < 23; x++) for (int z = 0; z < 23; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.AIR.defaultBlockState());
                h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
                h.assertTrue(Curves.create(level, pa, EndDir.S, pb, EndDir.W, RailTypes.RAIL) != null, "curve not built");
                Connection whole = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
                int n = Curves.segments(whole, owner);
                if (i >= n) break;
                var player = h.makeMockPlayer(GameType.CREATIVE);
                h.assertTrue(Curves.breakSection(level, owner, other, i, player), "breaking a section failed");
                double[] r = Curves.sectionRange(owner, whole, i);
                var mid = whole.geometry(owner).pointAt((r[0] + r[1]) / 2);
                BlockPos railAt = BlockPos.containing(mid.x, mid.y + 0.05, mid.z);
                if (railAt.equals(pa) || railAt.equals(pb)) continue;
                tried++;
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 10));
                boolean ok = Curves.splitAt(level, owner, other, i, player, InteractionHand.MAIN_HAND, i < n / 2);
                if (!ok) failed.add(far + "/" + i + "of" + n);
            }
        }
        h.assertTrue(failed.isEmpty(), "split failed at " + failed + " (of " + tried + ")");
        h.succeed();
    }

    /** Rails under a train can't be broken; a train left off the rails is packed up into items, nothing lost. */
    @GameTest(template = "empty24", timeoutTicks = 100)
    public static void strandedTrainPacksUp(GameTestHelper h) {
        floor(h);
        for (int x = 1; x <= 22; x++) h.setBlock(new BlockPos(x, 1, 10), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(5, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(6, 1, 10), StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, RailShape.EAST_WEST));
        h.setBlock(new BlockPos(5, 2, 10), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        ((ChestBlockEntity) h.getBlockEntity(new BlockPos(5, 2, 10))).setItem(0, new ItemStack(Items.DIAMOND, 5));
        h.setBlock(new BlockPos(6, 2, 10), StockRegistry.TRAIN_CONTROLS.get().defaultBlockState().setValue(TrainControlsBlock.FACING, Direction.EAST));
        h.assertTrue(TrainAssembly.assemble(h.getLevel(), h.absolutePos(new BlockPos(6, 2, 10)), null), "assembly failed");
        var level = h.getLevel();
        h.runAfterDelay(10, () -> {
            List<TrainCar> found = level.getEntitiesOfClass(TrainCar.class, new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 4, 23));
            h.assertTrue(found.size() == 2, "expected 2 cars, found " + found.size());
            BlockPos under = found.get(0).blockPosition();
            if (!(level.getBlockState(under).getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock)) under = under.below();
            h.assertTrue(RailProtection.trainOn(level, under), "the rail under a car must count as having a train on it");
            // the rails go anyway (an explosion, say): the train can't be taken apart, but it can be packed up
            for (int x = 1; x <= 22; x++) level.setBlock(h.absolutePos(new BlockPos(x, 1, 10)), Blocks.AIR.defaultBlockState(), 2);
            Train t = found.get(0).train();
            h.assertTrue(!TrainAssembly.disassemble(level, t, t.resolve(level), null), "taking apart without rails should fail");
            h.assertTrue(TrainAssembly.packUp(level, t, t.resolve(level), null), "packing up failed");
            h.assertTrue(count(h, Items.DIAMOND) == 5, "the chest's diamonds should drop");
            h.assertTrue(count(h, Items.CHEST) == 1, "the chest should drop");
            h.assertTrue(count(h, StockRegistry.TRAIN_FRAME.get()) == 2, "both Train Frames should drop");
            h.assertTrue(count(h, StockRegistry.TRAIN_CONTROLS.get().asItem()) == 1, "the controls should drop");
            h.assertTrue(level.getEntitiesOfClass(TrainCar.class, new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 4, 23)).isEmpty(), "the cars should be gone");
            h.succeed();
        });
    }
}
