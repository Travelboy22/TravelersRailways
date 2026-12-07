package dev.travelboy.travelersrailways.gametest;

import dev.travelboy.travelersrailways.block.RailSigns;
import dev.travelboy.travelersrailways.block.SignWood;
import dev.travelboy.travelersrailways.init.ModItems;
import dev.travelboy.travelersrailways.item.RailSignItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Signs made of different woods: placing keeps the wood, the sign comes back in its wood, and the recipes pick the wood. */
@GameTestHolder("travelersrailways")
@PrefixGameTestTemplate(false)
public class SignWoodGameTests {
    private static void place(GameTestHelper h, ItemStack stack, BlockPos rel) {
        var player = h.makeMockPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(rel);
        Vec3 hit = new Vec3(abs.getX() + 0.8, abs.getY() + 0.1, abs.getZ() + 0.5);
        var ctx = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(hit, Direction.UP, abs, false));
        stack.getItem().useOn(ctx);
    }

    private static ItemStack wooden(Item item, SignWood wood) {
        return RailSignItem.withWood(new ItemStack(item), wood);
    }

    @GameTest(template = "empty24")
    public static void woodSurvivesPlacingAndBreaking(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] at = {new BlockPos(3, 1, 3), new BlockPos(6, 1, 3), new BlockPos(9, 1, 3)};
        for (BlockPos p : at) h.setBlock(p.below(), Blocks.STONE);
        for (BlockPos p : at) h.setBlock(p, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
        place(h, wooden(ModItems.STATION_SIGN.get(), SignWood.BIRCH), at[0]);
        place(h, wooden(ModItems.PATH_SIGNAL.get(), SignWood.CHERRY), at[1]);
        place(h, wooden(ModItems.JUNCTION_SIGN.get(), SignWood.WARPED), at[2]);
        h.assertBlockProperty(at[0], RailSigns.WOOD, SignWood.BIRCH);
        h.assertBlockProperty(at[1], RailSigns.WOOD, SignWood.CHERRY);
        h.assertBlockProperty(at[2], RailSigns.WOOD, SignWood.WARPED);

        Item[] items = {ModItems.STATION_SIGN.get(), ModItems.PATH_SIGNAL.get(), ModItems.JUNCTION_SIGN.get()};
        SignWood[] woods = {SignWood.BIRCH, SignWood.CHERRY, SignWood.WARPED};
        for (int i = 0; i < at.length; i++) {
            BlockPos abs = h.absolutePos(at[i]);
            BlockState state = level.getBlockState(abs);
            ItemStack pick = state.getBlock().getCloneItemStack(level, abs, state);
            h.assertTrue(pick.is(items[i]) && RailSignItem.wood(pick) == woods[i], "pick-block lost the wood: " + pick);
            List<ItemStack> drops = Block.getDrops(state, level, abs, level.getBlockEntity(abs));
            Item item = items[i];
            SignWood wood = woods[i];
            boolean found = drops.stream().anyMatch(s -> s.is(item) && RailSignItem.wood(s) == wood);
            h.assertTrue(found, "breaking should drop the sign in its wood, got " + drops);
        }
        // a default (spruce) sign stays a plain stack, so it stacks with signs from older versions
        h.assertTrue(ItemStack.isSameItemSameTags(wooden(ModItems.STATION_SIGN.get(), SignWood.SPRUCE), new ItemStack(ModItems.STATION_SIGN.get())),
            "a spruce sign should have no wood tag");
        h.succeed();
    }

    private static ItemStack craft(GameTestHelper h, ItemStack... grid) {
        ServerLevel level = h.getLevel();
        AbstractContainerMenu menu = new DummyMenu();
        TransientCraftingContainer input = new TransientCraftingContainer(menu, 3, 3);
        for (int i = 0; i < grid.length; i++) input.setItem(i, grid[i]);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .map(r -> r.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty24")
    public static void recipesPickTheWood(GameTestHelper h) {
        ItemStack station = craft(h, new ItemStack(Items.BIRCH_SIGN), new ItemStack(Items.IRON_INGOT));
        h.assertTrue(station.is(ModItems.STATION_SIGN.get()) && station.getCount() == 2 && RailSignItem.wood(station) == SignWood.BIRCH,
            "birch sign + iron should make two birch station signs, got " + station);
        ItemStack signal = craft(h, new ItemStack(Items.REDSTONE_TORCH), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.DARK_OAK_PLANKS));
        h.assertTrue(signal.is(ModItems.SIGNAL_SIGN.get()) && RailSignItem.wood(signal) == SignWood.DARK_OAK, "dark oak signal expected, got " + signal);
        ItemStack path = craft(h, wooden(ModItems.SIGNAL_SIGN.get(), SignWood.MANGROVE), new ItemStack(Items.REDSTONE), new ItemStack(Items.LAPIS_LAZULI));
        h.assertTrue(path.is(ModItems.PATH_SIGNAL.get()) && RailSignItem.wood(path) == SignWood.MANGROVE, "path signal should keep the wood, got " + path);
        ItemStack rewood = craft(h, new ItemStack(ModItems.JUNCTION_SIGN.get()), new ItemStack(Items.CHERRY_PLANKS));
        h.assertTrue(rewood.is(ModItems.JUNCTION_SIGN.get()) && rewood.getCount() == 1 && RailSignItem.wood(rewood) == SignWood.CHERRY,
            "a plank should change a sign's wood, got " + rewood);
        ItemStack same = craft(h, wooden(ModItems.JUNCTION_SIGN.get(), SignWood.CHERRY), new ItemStack(Items.CHERRY_PLANKS));
        h.assertTrue(same.isEmpty(), "re-wooding to the same wood should not match");
        ItemStack bamboo = craft(h, new ItemStack(Items.COMPASS), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.BAMBOO_PLANKS));
        h.assertTrue(RailSignItem.wood(bamboo) == SignWood.BAMBOO, "bamboo junction sign expected, got " + bamboo);
        h.assertTrue(SignWood.of(new ItemStack(Items.STRIPPED_CRIMSON_STEM)) == SignWood.CRIMSON, "stripped crimson stem is crimson");
        h.assertTrue(SignWood.of(new ItemStack(Items.DARK_OAK_PLANKS)) == SignWood.DARK_OAK, "dark oak is not oak");
        h.succeed();
    }

    /** A menu with no slots, for crafting containers in tests (a named class: see CarWorkstations on anonymous subclasses). */
    static final class DummyMenu extends AbstractContainerMenu {
        DummyMenu() { super(null, -1); }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player player) { return true; }
    }
}
