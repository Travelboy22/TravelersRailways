package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import dev.travelboy.travelersrailways.block.CustomRailBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.curve.Curves;
import dev.travelboy.travelersrailways.curve.EndDir;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rails made by a KubeJS startup script ({@code run/kubejs/startup_scripts/copper_rail.js} in the dev setup:
 * max speed 0.25, curve radius at least 12, slope at most 0.25, half-cost curves). Passes without checking anything
 * when that script isn't installed.
 */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class CustomRailGameTests {
    private static final ResourceLocation COPPER = ResourceLocation.fromNamespaceAndPath("kubejs", "copper_rail");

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
    public static void kubejsRailType(GameTestHelper h) {
        RailType copper = RailTypes.get(COPPER);
        if (copper == null) { h.succeed(); return; }
        Block block = BuiltInRegistries.BLOCK.get(COPPER);
        h.assertTrue(block instanceof CustomRailBlock, "kubejs:copper_rail is not a Traveler's Railways rail: " + block);
        h.assertTrue(copper.maxSpeed == 0.25 && copper.minRadius() == 12 && copper.maxSlope() == 0.25, "script values not applied");
        h.assertTrue(block.defaultBlockState().is(net.minecraft.tags.BlockTags.RAILS), "not tagged minecraft:rails");
        h.assertTrue(RailTypes.byItem(new net.minecraft.world.item.ItemStack(block.asItem())) == copper, "rail item not recognised for curves");
        var level = h.getLevel();
        floor(h);
        // an 8-block curve is fine for plain rail but too tight for copper
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(10, 1, 10));
        h.assertTrue(Curves.check(level, a, EndDir.S, b, EndDir.W, copper) != null, "copper rail accepted an 8-block curve");
        // a 14-block curve starting from a copper rail: the end keeps copper and turns back into it when removed
        h.setBlock(new BlockPos(2, 1, 2), block.defaultBlockState());
        h.assertTrue(Curves.plainType(level.getBlockState(a)) == copper, "copper rail not usable as a curve end");
        BlockPos far = h.absolutePos(new BlockPos(16, 1, 16));
        h.assertTrue(Curves.create(level, a, EndDir.S, far, EndDir.W, copper) != null, "copper curve not built");
        var endState = level.getBlockState(a);
        h.assertTrue(endState.getBlock() instanceof TrackAnchorBlock && endState.getValue(TrackAnchorBlock.CUSTOM), "end block should hide its model");
        var end = (TrackAnchorBlockEntity) level.getBlockEntity(a);
        h.assertTrue(end.baseType() == copper && end.connections().get(0).type() == copper, "end or piece lost its kind");
        Curves.removePiece(level, a, end.connections().get(0), false);
        h.assertTrue(level.getBlockState(a).is(block), "end did not turn back into copper rail: " + level.getBlockState(a));
        h.succeed();
    }

    /** Carts on copper rail are held to its top speed. */
    @GameTest(template = "empty24", timeoutTicks = 200)
    public static void kubejsRailSpeed(GameTestHelper h) {
        RailType copper = RailTypes.get(COPPER);
        if (copper == null) { h.succeed(); return; }
        floor(h);
        Block block = BuiltInRegistries.BLOCK.get(COPPER);
        for (int z = 1; z < 23; z++) h.getLevel().setBlock(h.absolutePos(new BlockPos(4, 1, z)), block.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH), 2);
        Minecart cart = EntityType.MINECART.create(h.getLevel());
        Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 1, 2)));
        cart.setPos(p.x, p.y, p.z);
        cart.setDeltaMovement(0, 0, 1.0);
        h.getLevel().addFreshEntity(cart);
        double[] last = {0};
        h.startSequence()
            .thenIdle(3)
            .thenExecute(() -> last[0] = cart.position().z)
            .thenIdle(1)
            .thenExecute(() -> {
                double step = cart.position().z - last[0];
                h.assertTrue(step > 0.05 && step <= 0.25 + 1.0E-3, "cart moved " + step + " blocks in a tick on copper rail (max 0.25)");
            })
            .thenSucceed();
    }
}
