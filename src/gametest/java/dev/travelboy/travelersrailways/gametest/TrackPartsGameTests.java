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

    /** Cutting a curve at a gap puts an end block there; breaking one half away leaves an end a new curve can start from. */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void curveCutAtGap(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        TrackAnchorBlockEntity ea = (TrackAnchorBlockEntity) level.getBlockEntity(pa);
        int n = Curves.segments(ea.connectionTo(pb), pa);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int gap = n / 2;
        h.assertTrue(Curves.breakSection(level, owner, other, gap, player), "breaking a section failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAIL, 10));
        h.assertTrue(Curves.cutAt(level, owner, other, gap, player, InteractionHand.MAIN_HAND), "cutting failed");

        Connection first = ea.anyConnection(EndDir.S);
        h.assertTrue(first != null && !first.other().equals(pb), "the first end should now lead to a new end block");
        BlockPos pc = first.other();
        h.assertTrue(level.getBlockEntity(pc) instanceof TrackAnchorBlockEntity, "there should be an end block at the cut");
        TrackAnchorBlockEntity ec = (TrackAnchorBlockEntity) level.getBlockEntity(pc);
        h.assertTrue(ec.connections().size() == 2, "the new end should join both halves");
        Connection second = ec.connectionTo(pb);
        h.assertTrue(second != null && ((TrackAnchorBlockEntity) level.getBlockEntity(pb)).connectionTo(pc) != null, "the second half should run on to the far end");
        int kept = Curves.railsLeft(first, pa) + Curves.railsLeft(second, pc) + 1 + player.getMainHandItem().getCount() + count(h, Items.RAIL);
        h.assertTrue(kept == n - 1 + 1 + 10, "rails should be neither made nor lost by cutting: " + kept + " vs " + (n + 10));
        h.assertTrue(Curves.follow(level, pa, EndDir.S) != null, "a cut with nothing missing still carries trains");

        // break the far half away in one go: the cut end then has a free side to lay a new curve from
        BlockPos o2 = pc.asLong() < pb.asLong() ? pc : pb;
        h.assertTrue(Curves.breakPiece(level, o2, o2 == pc ? pb : pc, player), "breaking the whole half failed");
        h.assertTrue(ec.connections().size() == 1, "the cut end should keep only the first half");
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurvePlacement.startFrom(level, pc, player) != null, "a new curve should start from the cut end");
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
