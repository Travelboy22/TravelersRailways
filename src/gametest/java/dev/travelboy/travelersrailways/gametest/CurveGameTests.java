package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dev-only tests for curve pieces (phase 2: shape, limits, building, saving, breaking). */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class CurveGameTests {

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

    @GameTest(template = "empty24")
    public static void quarterCurveShape(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(10, 1, 10);
        CurveGeometry g = CurveGeometry.of(a, EndDir.S, b, EndDir.W);
        h.assertTrue(g.length > 11.5 && g.length < 14, "quarter curve of radius 8 should be ~12.6 long, was " + g.length);
        h.assertTrue(g.minRadius() > 7, "radius too small: " + g.minRadius());
        h.assertTrue(g.maxSlope() < 1.0E-6, "flat curve has a slope");
        var start = g.tangentAt(0);
        h.assertTrue(start.z > 0.99, "piece must leave the first end heading south, tangent " + start);
        var endT = g.tangentAt(g.length);
        h.assertTrue(endT.x > 0.99, "piece must arrive at the second end heading east, tangent " + endT);
        h.assertTrue(g.pointAt(g.length).distanceTo(CurveGeometry.endPoint(b)) < 1.0E-6, "piece does not end at the second block");
        // straight diagonal: same length as the straight line
        CurveGeometry d = CurveGeometry.of(a, EndDir.SE, new BlockPos(8, 1, 8), EndDir.NW);
        h.assertTrue(Math.abs(d.length - Math.sqrt(72)) < 0.05, "diagonal straight piece has wrong length " + d.length);
        h.succeed();
    }

    @GameTest(template = "empty24")
    public static void curveLimits(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2));
        h.assertTrue(Curves.check(level, a, EndDir.S, h.absolutePos(new BlockPos(10, 1, 10)), EndDir.W) == null, "a radius-8 curve should be allowed");
        h.assertTrue(Curves.check(level, a, EndDir.S, h.absolutePos(new BlockPos(5, 1, 5)), EndDir.W) != null, "a radius-3 curve should be too sharp");
        h.assertTrue(Curves.check(level, a, EndDir.S, h.absolutePos(new BlockPos(2, 5, 10)), EndDir.N) != null, "4 up over 8 should be too steep");
        h.assertTrue(Curves.check(level, a, EndDir.S, h.absolutePos(new BlockPos(2, 2, 10)), EndDir.N) == null, "1 up over 8 should be allowed");
        h.assertTrue(Curves.check(level, a, EndDir.N, h.absolutePos(new BlockPos(10, 1, 10)), EndDir.W) != null, "an end facing away must be refused");
        h.setBlock(new BlockPos(2, 1, 6), Blocks.STONE);
        h.assertTrue(Curves.check(level, a, EndDir.S, h.absolutePos(new BlockPos(2, 1, 12)), EndDir.N) != null, "a stone block in the way must be refused");
        h.succeed();
    }

    @GameTest(template = "empty24")
    public static void buildSaveAndBreak(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(10, 1, 10);
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        CurveGeometry g = Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL);
        h.assertTrue(g != null, "curve not built");
        h.assertBlockPresent(ModBlocks.TRACK_ANCHOR.get(), ra);
        h.assertBlockPresent(ModBlocks.TRACK_ANCHOR.get(), rb);
        h.assertBlockProperty(rb, TrackAnchorBlock.SHAPE, RailShape.EAST_WEST);
        TrackAnchorBlockEntity ea = (TrackAnchorBlockEntity) h.getBlockEntity(ra);
        TrackAnchorBlockEntity eb = (TrackAnchorBlockEntity) h.getBlockEntity(rb);
        h.assertTrue(ea.connections().size() == 1 && eb.connections().size() == 1, "both ends must know the piece");
        h.assertTrue(ea.owned().size() + eb.owned().size() == 1, "exactly one end must own (draw) the piece");
        // save / load keeps the piece
        CompoundTag saved = ea.saveWithFullMetadata(level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(ea.getBlockPos(), ea.getBlockState(), saved, level.registryAccess());
        h.assertTrue(loaded instanceof TrackAnchorBlockEntity t && t.connections().equals(ea.connections()), "save/load lost the piece");
        // a second piece the other way from the same end works, a third does not
        h.assertTrue(!ea.canAdd(EndDir.S), "same direction used twice");
        h.assertTrue(ea.canAdd(EndDir.N), "the other way should still be free");
        // breaking one end removes the piece, drops its rails and turns the other end back into a plain rail
        h.destroyBlock(ra);
        h.assertBlockState(rb, s -> s.is(Blocks.RAIL) && s.getValue(RailBlock.SHAPE) == RailShape.EAST_WEST, () -> "far end not turned back into a rail");
        int rails = 0;
        for (ItemEntity it : h.getEntities(net.minecraft.world.entity.EntityType.ITEM)) if (it.getItem().is(Items.RAIL)) rails += it.getItem().getCount();
        int expected = Curves.cost(g); // the piece's rails (the test helper breaks blocks without their own loot)
        int found = rails;
        h.assertTrue(rails == expected, "expected " + expected + " rails dropped, found " + found);
        h.succeed();
    }
    /** The start picks the open end of a line of rails; the target faces the way the player looks; rails are counted. */
    @GameTest(template = "empty24")
    public static void placementPlan(GameTestHelper h) {
        floor(h);
        for (int z = 1; z <= 5; z++) h.setBlock(new BlockPos(4, 1, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        var level = h.getLevel();
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setYRot(0); // looking south
        var start = dev.travelboy.travelersrailways.curve.CurvePlacement.startFrom(level, h.absolutePos(new BlockPos(4, 1, 5)), player);
        h.assertTrue(start != null && start.dir() == EndDir.S, "start should leave the open (south) end, got " + start);
        player.setYRot(180); // looking north: the end of the line still decides
        var start2 = dev.travelboy.travelersrailways.curve.CurvePlacement.startFrom(level, h.absolutePos(new BlockPos(4, 1, 1)), player);
        h.assertTrue(start2 != null && start2.dir() == EndDir.N, "start at the north end should leave north, got " + start2);
        // aim at the ground 8 south-east, facing east: the piece arrives heading east, so it leaves the target west
        player.setYRot(-90);
        BlockPos ground = h.absolutePos(new BlockPos(12, 0, 13));
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(ground).add(0, 0.5, 0),
            net.minecraft.core.Direction.UP, ground, false);
        var plan = dev.travelboy.travelersrailways.curve.CurvePlacement.plan(level, player, start, hit);
        h.assertTrue(plan.target() != null && plan.target().pos().equals(ground.above()) && plan.target().dir() == EndDir.W,
            "target should be the block above the ground, leaving west; got " + plan.target());
        h.assertTrue(plan.problem() != null, "a player with no rails must be refused");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(Items.RAIL, 64));
        plan = dev.travelboy.travelersrailways.curve.CurvePlacement.plan(level, player, start, hit);
        var problem = plan.problem();
        h.assertTrue(problem == null, "should be buildable with 64 rails: " + (problem == null ? "" : problem.getString()));
        h.succeed();
    }
    private static void line(GameTestHelper h, int x1, int z1, int x2, int z2, int y) {
        RailShape shape = x1 == x2 ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                h.setBlock(new BlockPos(x, y, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
    }

    private static net.minecraft.world.entity.vehicle.Minecart cart(GameTestHelper h, int x, int y, int z, double vx, double vz) {
        var cart = net.minecraft.world.entity.EntityType.MINECART.create(h.getLevel());
        var c = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, y, z)));
        cart.setPos(c.x, c.y, c.z);
        cart.setDeltaMovement(vx, 0, vz);
        h.getLevel().addFreshEntity(cart);
        return cart;
    }

    /**
     * A cart pushed back the way it came across a joint between two pieces (here, a curve split at a gap and joined
     * up again) rides on to the piece before it, as it does going forwards; it doesn't drop off the track there.
     */
    @GameTest(template = "empty24", timeoutTicks = 300)
    public static void cartReversesThroughJoint(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(12, 1, 12);
        for (int z = 0; z <= 1; z++) h.setBlock(new BlockPos(2, 1, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.setBlock(ra, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var whole = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int gap = Curves.segments(whole, owner) / 2;
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        h.assertTrue(Curves.breakSection(level, owner, other, gap, player), "breaking a section failed");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Items.RAIL, 10));
        h.assertTrue(Curves.splitAt(level, owner, other, gap, player, net.minecraft.world.InteractionHand.MAIN_HAND, true), "split failed");
        double[] r = Curves.sectionRange(owner, whole, gap);
        Curves.Join join = Curves.joinNear(level, whole.geometry(owner).pointAt((r[0] + r[1]) / 2), dev.travelboy.travelersrailways.api.RailTypes.RAIL);
        h.assertTrue(join != null && Curves.join(level, join, player, dev.travelboy.travelersrailways.api.RailTypes.RAIL), "join failed");
        var c = cart(h, 2, 1, 2, 0, 0.6);
        int[] phase = {0};
        h.onEachTick(() -> {
            var ride = dev.travelboy.travelersrailways.curve.CurveRiding.ride(c);
            // once well past the first joint, push it back the way it came
            if (phase[0] == 0 && ride != null && !ride.key().equals(dev.travelboy.travelersrailways.curve.CurveRiding.PieceKey.of(pa, ride.piece.other()))
                && ride.s > 0.3) {
                phase[0] = 1;
                c.setDeltaMovement(c.getDeltaMovement().scale(-3));
            }
            if (phase[0] == 1) {
                boolean onRail = level.getBlockState(c.blockPosition()).is(net.minecraft.tags.BlockTags.RAILS);
                h.assertTrue(ride != null || onRail, "the cart dropped off the track going backwards at " + c.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO))));
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(phase[0] == 1, "the cart never got past the first joint");
            h.assertTrue(c.getZ() - h.absolutePos(BlockPos.ZERO).getZ() < 2.6, "the cart should have come all the way back off the curve");
        });
    }

    /**
     * A minecart, and a Traveler's Railways locomotive, can be put down anywhere along a curve piece (not only on its
     * end blocks), and ride the curve from there; nothing is left behind where they were put down.
     */
    @GameTest(template = "empty24", timeoutTicks = 60)
    public static void vehiclesPlaceOnCurve(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(12, 1, 12);
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var c = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(c, owner);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        // a plain minecart, a third of the way along
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Items.MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, n / 3, player, net.minecraft.world.InteractionHand.MAIN_HAND),
            "a minecart should go down on the curve");
        var carts = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Minecart.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23));
        h.assertTrue(carts.size() == 1 && dev.travelboy.travelersrailways.curve.CurveRiding.ride(carts.get(0)) != null, "the minecart should be riding the curve");
        h.assertTrue(player.getMainHandItem().isEmpty(), "the minecart should be used up");
        for (int x = 0; x < 23; x++) for (int z = 0; z < 23; z++) {
            BlockPos p = h.absolutePos(new BlockPos(x, 1, z));
            if (!p.equals(pa) && !p.equals(pb)) h.assertTrue(!level.getBlockState(p).is(net.minecraft.tags.BlockTags.RAILS), "a rail was left at " + p);
        }
        // a locomotive, two thirds of the way along
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(dev.travelboy.travelersrailways.stock.StockKind.STEAM_LOCOMOTIVE.item()));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, 2 * n / 3, player, net.minecraft.world.InteractionHand.MAIN_HAND),
            "a locomotive should go down on the curve");
        var locos = level.getEntitiesOfClass(dev.travelboy.travelersrailways.stock.TrainCar.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23));
        h.assertTrue(!locos.isEmpty() && locos.get(0).train() != null, "the locomotive's cars should be a train");
        h.assertTrue(locos.stream().anyMatch(dev.travelboy.travelersrailways.curve.CurveRiding::riding), "the locomotive should be on the curve");
        h.succeed();
    }

    /**
     * On a curve, a furnace minecart runs on coal like on rails (and stands still without), and carts bump each
     * other: one rolling into another standing on the curve sets it going.
     */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void furnaceCartAndBumpsOnCurve(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(18, 1, 18);
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var c = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(c, owner);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var all = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23);
        // a furnace minecart near the start, and a standing minecart further on
        int near = owner.equals(pa) ? 3 : n - 4, far = owner.equals(pa) ? n / 2 : n - 1 - n / 2;
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.FURNACE_MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, near, player, hand), "furnace cart not placed");
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, far, player, hand), "minecart not placed");
        var furnace = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.MinecartFurnace.class, all).get(0);
        var cart = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Minecart.class, all).get(0);
        var start = furnace.position();
        var cartStart = cart.position();
        h.runAfterDelay(20, () -> h.assertTrue(furnace.position().distanceTo(start) < 0.2, "a furnace cart without fuel should stand still"));
        // feed it coal from behind (the start end of the curve): it sets off along the curve, away from the player
        h.runAfterDelay(21, () -> {
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pa).add(0, 0, -1));
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.COAL, 4));
            furnace.interact(player, hand);
        });
        h.runAfterDelay(60, () -> h.assertTrue(furnace.position().distanceTo(start) > 3, "a fed furnace cart should drive along the curve"));
        h.succeedWhen(() -> h.assertTrue(cart.position().distanceTo(cartStart) > 1, "the furnace cart should have bumped the minecart along"));
    }

    /**
     * A furnace cart driving a crowd of carts into the end of the line: they bunch up nose to tail but never into or
     * through each other (crammed carts are what Railcraft blows up).
     */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void crowdedCartsKeepApartOnCurve(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(18, 1, 18);
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var c = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(c, owner);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var all = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23);
        // a furnace cart near the start, and a row of minecarts ahead of it, every other section
        int first = owner.equals(pa) ? 3 : n - 4, step = owner.equals(pa) ? 2 : -2;
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.FURNACE_MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, first, player, hand), "furnace cart not placed");
        for (int i = 1; i <= 8; i++) {
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.MINECART));
            h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, first + step * (i + 1), player, hand), "minecart " + i + " not placed");
        }
        var furnace = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.MinecartFurnace.class, all).get(0);
        h.runAfterDelay(5, () -> {
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pa).add(0, 0, -1));
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.COAL, 8));
            furnace.interact(player, hand);
        });
        double[] closest = {Double.MAX_VALUE};
        String[] where = {""};
        long[] tick = {0};
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        h.onEachTick(() -> {
            tick[0]++;
            var carts = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class, all);
            for (int i = 0; i < carts.size(); i++)
                for (int j = i + 1; j < carts.size(); j++) {
                    var a = carts.get(i);
                    var b = carts.get(j);
                    double d = a.position().distanceTo(b.position());
                    if (d < closest[0]) {
                        closest[0] = d;
                        where[0] = "tick " + tick[0] + " at " + a.position().subtract(o.getX(), o.getY(), o.getZ()) + (dev.travelboy.travelersrailways.curve.CurveRiding.riding(a) ? " riding" : " not riding")
                            + " / " + b.position().subtract(o.getX(), o.getY(), o.getZ()) + (dev.travelboy.travelersrailways.curve.CurveRiding.riding(b) ? " riding" : " not riding");
                    }
                }
        });
        h.runAfterDelay(380, () -> {
            var carts = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class, all);
            h.assertTrue(carts.size() == 9, "carts lost: " + carts.size());
            // a cart stopped at the end of the line is put back on its block, and can briefly come up close to the
            // one behind, which then steps back: never into it, and a cart length apart once settled
            h.assertTrue(closest[0] > 0.6, "carts ran into each other: " + closest[0] + " apart, " + where[0]);
            for (int i = 0; i < carts.size(); i++)
                for (int j = i + 1; j < carts.size(); j++)
                    h.assertTrue(carts.get(i).position().distanceTo(carts.get(j).position()) > 0.9, "carts left crammed together: "
                        + carts.get(i).position().subtract(o.getX(), o.getY(), o.getZ()) + " / " + carts.get(j).position().subtract(o.getX(), o.getY(), o.getZ()));
            h.assertTrue(furnace.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(pa)) > 6, "the furnace cart never pushed the crowd along");
            h.succeed();
        });
    }

    /**
     * Breaking one section of a curve breaks only the cart on that section: carts elsewhere on the curve stay on it,
     * and one driven towards the gap stops short of it.
     */
    @GameTest(template = "empty24", timeoutTicks = 400)
    public static void breakingASectionSparesOtherCarts(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        BlockPos ra = new BlockPos(2, 1, 2), rb = new BlockPos(18, 1, 18);
        h.assertTrue(Curves.create(level, h.absolutePos(ra), EndDir.S, h.absolutePos(rb), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        BlockPos pa = h.absolutePos(ra), pb = h.absolutePos(rb);
        BlockPos owner = pa.asLong() < pb.asLong() ? pa : pb, other = owner == pa ? pb : pa;
        var c = ((TrackAnchorBlockEntity) level.getBlockEntity(owner)).connectionTo(other);
        int n = Curves.segments(c, owner);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var all = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(23, 6, 23);
        boolean fromA = owner.equals(pa);
        int furnaceAt = fromA ? 2 : n - 3, cartAt = fromA ? 4 : n - 5, gap = fromA ? n - 3 : 2;
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.FURNACE_MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, furnaceAt, player, hand), "furnace cart not placed");
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, cartAt, player, hand), "minecart not placed");
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.MINECART));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, owner, other, gap, player, hand), "minecart on the doomed section not placed");
        var furnace = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.MinecartFurnace.class, all).get(0);
        var g = c.geometry(owner);
        double[] gr = Curves.sectionRange(owner, c, gap);
        net.minecraft.world.phys.Vec3 gapMid = g.pointAt((gr[0] + gr[1]) / 2);
        h.runAfterDelay(5, () -> {
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class, all).size() == 3, "carts not all there");
            h.assertTrue(Curves.breakSection(level, owner, other, gap, player), "breaking a section failed");
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pa).add(0, 0, -1));
            player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(Items.COAL, 8));
            furnace.interact(player, hand);
        });
        h.runAfterDelay(10, () -> {
            var carts = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class, all);
            h.assertTrue(carts.size() == 2, "only the cart on the broken section should break, " + carts.size() + " left");
            for (var cart : carts) h.assertTrue(dev.travelboy.travelersrailways.curve.CurveRiding.riding(cart), "a cart off the broken section fell off the curve");
        });
        h.runAfterDelay(380, () -> {
            var carts = level.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class, all);
            h.assertTrue(carts.size() == 2, "carts lost: " + carts.size());
            for (var cart : carts) {
                h.assertTrue(dev.travelboy.travelersrailways.curve.CurveRiding.riding(cart), "a cart came off the curve at " + cart.position());
                double toGap = cart.position().distanceTo(gapMid);
                h.assertTrue(toGap > 0.9, "a cart ran into the gap: " + toGap + " from its middle");
            }
            h.assertTrue(furnace.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(pa)) > 6, "the furnace cart never drove up to the gap");
            h.succeed();
        });
    }

    /** A plain minecart rolls round a (powered) 90-degree curve piece and carries on along the rails after it. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void cartRidesCurve(GameTestHelper h) {
        floor(h);
        line(h, 2, 1, 2, 5, 1);
        for (int z = 1; z <= 3; z++) {
            h.setBlock(new BlockPos(2, 0, z), Blocks.REDSTONE_BLOCK);
            h.setBlock(new BlockPos(2, 1, z), Blocks.POWERED_RAIL.defaultBlockState().setValue(net.minecraft.world.level.block.PoweredRailBlock.SHAPE, RailShape.NORTH_SOUTH)
                .setValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED, true));
        }
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 5)), EndDir.S, h.absolutePos(new BlockPos(10, 1, 13)), EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL) != null, "curve not built");
        line(h, 11, 13, 20, 13, 1);
        var c = cart(h, 2, 1, 1, 0, 0.4);
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        boolean[] rode = {false};
        h.onEachTick(() -> { if (dev.travelboy.travelersrailways.curve.CurveRiding.ride(c) != null) rode[0] = true; });
        h.succeedWhen(() -> {
            h.assertTrue(rode[0], "cart never rode the curve");
            h.assertTrue(c.getX() - origin.getX() > 12 && Math.abs(c.getZ() - origin.getZ() - 13.5) < 0.1,
                "cart not out on the rails after the curve: " + c.position().subtract(origin.getX(), origin.getY(), origin.getZ()));
        });
    }

    /** A cart with speed climbs a gentle slope piece and comes out on the higher rail. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void cartClimbsSlope(GameTestHelper h) {
        floor(h);
        line(h, 2, 1, 2, 4, 1);
        for (int z = 1; z <= 3; z++) {
            h.setBlock(new BlockPos(2, 0, z), Blocks.REDSTONE_BLOCK);
            h.setBlock(new BlockPos(2, 1, z), Blocks.POWERED_RAIL.defaultBlockState().setValue(net.minecraft.world.level.block.PoweredRailBlock.SHAPE, RailShape.NORTH_SOUTH)
                .setValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED, true));
        }
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 4)), EndDir.S, h.absolutePos(new BlockPos(2, 2, 14)), EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL) != null, "slope not built");
        for (int z = 15; z <= 20; z++) h.setBlock(new BlockPos(2, 1, z), Blocks.STONE);
        line(h, 2, 15, 2, 20, 2);
        var c = cart(h, 2, 1, 1, 0, 0.4);
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        h.succeedWhen(() -> h.assertTrue(c.getZ() - origin.getZ() > 16 && c.getY() - origin.getY() > 1.9,
            "cart not up on the higher rail: " + c.position().subtract(origin.getX(), origin.getY(), origin.getZ())));
    }

    /** Routing follows a curve piece to a station beyond it; a signal's section includes the piece. */
    @GameTest(template = "empty24")
    public static void routeAndSectionAcrossCurve(GameTestHelper h) {
        floor(h);
        line(h, 4, 1, 4, 3, 1);
        h.setBlock(new BlockPos(4, 1, 4), ModBlocks.JUNCTION_RAIL.get());
        line(h, 4, 5, 4, 20, 1);
        h.setBlock(new BlockPos(5, 1, 4), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        h.assertTrue(Curves.create(h.getLevel(), h.absolutePos(new BlockPos(5, 1, 4)), EndDir.E, h.absolutePos(new BlockPos(13, 1, 12)), EndDir.N, dev.travelboy.travelersrailways.api.RailTypes.RAIL) != null, "curve not built");
        line(h, 13, 13, 13, 20, 1);
        h.setBlock(new BlockPos(13, 1, 17), ModBlocks.STATION_RAIL.get().defaultBlockState());
        ((dev.travelboy.travelersrailways.block.StationBlockEntity) h.getBlockEntity(new BlockPos(13, 1, 17))).setStationName("Curvy");
        var network = dev.travelboy.travelersrailways.rail.RailNetwork.get(h.getLevel());
        network.invalidate();
        var route = network.route(h.absolutePos(new BlockPos(4, 1, 4)), net.minecraft.core.Direction.SOUTH, "Curvy");
        h.assertTrue(route.equals(java.util.Optional.of(net.minecraft.core.Direction.EAST)), "route should take the curve (east), got " + route);
        // a signal on the straight before the curve: its section reaches round the curve
        h.setBlock(new BlockPos(13, 1, 19), ModBlocks.SIGNAL_RAIL.get().defaultBlockState()
            .setValue(dev.travelboy.travelersrailways.block.SignalRailBlock.FACING, net.minecraft.core.Direction.NORTH)
            .setValue(dev.travelboy.travelersrailways.block.SignalRailBlock.SHAPE, RailShape.NORTH_SOUTH));
        network.invalidate();
        var section = network.section(h.absolutePos(new BlockPos(13, 1, 19)), net.minecraft.core.Direction.NORTH);
        h.assertTrue(!section.pieces().isEmpty(), "section does not include the curve piece");
        h.assertTrue(section.contains(h.absolutePos(new BlockPos(5, 1, 4))), "section does not reach the far end of the curve");
        h.succeed();
    }

    /** Every kind of rail has its own curve limits and cost; pieces remember their kind. */
    @GameTest(template = "empty24")
    public static void railTypeCurveLimits(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(10, 1, 10));
        BlockPos up = h.absolutePos(new BlockPos(2, 2, 18));
        dev.travelboy.travelersrailways.api.RailType rail = dev.travelboy.travelersrailways.api.RailTypes.RAIL;
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, rail) == null, "plain rail should make an 8-block curve");
        var wide = dev.travelboy.travelersrailways.api.RailType.of("test:wide").curveMinRadius(12.0);
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, wide) != null, "a 12-block minimum radius must refuse an 8-block curve");
        var exact = dev.travelboy.travelersrailways.api.RailType.of("test:exact").curveMinRadius(8.0);
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, exact) == null, "a quarter circle of exactly the minimum radius must be allowed");
        h.assertTrue(Curves.check(level, a, EndDir.S, up, EndDir.N, rail) == null, "plain rail should climb 1 in 16");
        var flat = dev.travelboy.travelersrailways.api.RailType.of("test:flat").curveMaxSlope(0.0);
        h.assertTrue(Curves.check(level, a, EndDir.S, up, EndDir.N, flat) != null, "a rail without slopes must refuse to climb");
        var stiff = dev.travelboy.travelersrailways.api.RailType.of("test:stiff").curves(false);
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, stiff) != null, "a rail that can't curve must refuse");
        var shortType = dev.travelboy.travelersrailways.api.RailType.of("test:short").curveMaxLength(6);
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, shortType) != null, "a 6-block maximum must refuse a 12-block piece");
        CurveGeometry g = CurveGeometry.of(a, EndDir.S, b, EndDir.W);
        var cheap = dev.travelboy.travelersrailways.api.RailType.of("test:cheap").curveCost(0.5);
        int full = Curves.cost(g, rail), half = Curves.cost(g, cheap);
        h.assertTrue(half < full && half >= full / 2, "half-cost rail should cost about half: " + half + " vs " + full);
        // pieces keep their kind through saving, and old saves' "powered" flag still loads
        var c = new dev.travelboy.travelersrailways.curve.Connection(b, EndDir.S, EndDir.W, dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL);
        h.assertTrue(dev.travelboy.travelersrailways.curve.Connection.load(c.save()).type() == dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL, "type lost on save");
        var old = new net.minecraft.nbt.CompoundTag();
        old.putLong("other", b.asLong()); old.putString("mine", "S"); old.putString("theirs", "W"); old.putBoolean("powered", true);
        h.assertTrue(dev.travelboy.travelersrailways.curve.Connection.load(old).type() == dev.travelboy.travelersrailways.api.RailTypes.POWERED_RAIL, "old powered piece not loaded as powered rail");
        h.succeed();
    }

    /** Left-clicking while laying a curve forgets the chosen start instead of breaking the block. */
    @GameTest(template = "empty24", timeoutTicks = 20)
    public static void leftClickCancelsCurve(GameTestHelper h) {
        clearArea(h);
        for (int x = 3; x <= 8; x++) {
            h.setBlock(new BlockPos(x, 0, 5), Blocks.STONE);
            h.setBlock(new BlockPos(x, 1, 5), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        }
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.item.ItemStack rails = new net.minecraft.world.item.ItemStack(Items.RAIL, 64);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, rails);
        BlockPos end = h.absolutePos(new BlockPos(8, 1, 5));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, net.minecraft.world.InteractionHand.MAIN_HAND, end,
            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(end), net.minecraft.core.Direction.UP, end, false)));
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurvePlacement.selection(player.getMainHandItem()) != null, "right-clicking the end of a line should start a curve");
        var click = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock(player, end, net.minecraft.core.Direction.UP, net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(click);
        h.assertTrue(click.isCanceled(), "the left-click should not break the block");
        h.assertTrue(dev.travelboy.travelersrailways.curve.CurvePlacement.selection(player.getMainHandItem()) == null, "left-click should cancel the curve");
        h.succeed();
    }
}
