package dev.travelboy.travelersrailways.stock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Work blocks on built trains do their job: crafting tables, anvils, smithing tables, grindstones, stonecutters, looms
 * and cartography tables open their screens; furnaces, smokers and blast furnaces keep cooking while the train runs;
 * cauldrons take and give water and lava; composters compost.
 */
public final class CarWorkstations {
    private CarWorkstations() {}

    /** Where the screens of work blocks on a train "are": above the build limit, so nothing in the world is touched. */
    private static BlockPos nowhere(TrainCar car) {
        return new BlockPos(car.getBlockX(), car.level().getMaxBuildHeight() + 64, car.getBlockZ());
    }

    private static boolean near(TrainCar car, Player p) {
        return car.isAlive() && p.distanceToSqr(car) < 64;
    }

    /** True if the click was handled by a work block. */
    static boolean use(TrainCar car, Player player, InteractionHand hand, int slot) {
        if (!dev.travelboy.travelersrailways.config.RailConfig.WORK_BLOCKS.get()) return false;
        BlockState state = car.block(slot);
        Block b = state.getBlock();
        ContainerLevelAccess away = ContainerLevelAccess.create(car.level(), nowhere(car));
        Component title = b.getName();
        MenuProvider provider = null;
        if (b instanceof CraftingTableBlock && !(b instanceof SmithingTableBlock) && !(b instanceof FletchingTableBlock) && !(b instanceof CartographyTableBlock)) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarCraftingMenu(id, inv, away, car), title);
        } else if (b instanceof AnvilBlock) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarAnvilMenu(id, inv, away, car), title);
        } else if (b instanceof SmithingTableBlock) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarSmithingMenu(id, inv, away, car), title);
        } else if (b instanceof GrindstoneBlock) {
            // experience from the grindstone appears at the car
            ContainerLevelAccess here = ContainerLevelAccess.create(car.level(), car.blockPosition().above());
            provider = new SimpleMenuProvider((id, inv, p) -> new CarGrindstoneMenu(id, inv, here, car), title);
        } else if (b instanceof StonecutterBlock) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarStonecutterMenu(id, inv, away, car), title);
        } else if (b instanceof LoomBlock) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarLoomMenu(id, inv, away, car), title);
        } else if (b instanceof CartographyTableBlock) {
            provider = new SimpleMenuProvider((id, inv, p) -> new CarCartographyTableMenu(id, inv, away, car), title);
        } else if (b instanceof AbstractFurnaceBlock) {
            BlockEntity be = live(car, slot);
            if (be instanceof MenuProvider mp) provider = mp;
        } else if (b instanceof ComposterBlock) {
            return compost(car, player, hand, slot, state);
        } else if (b instanceof AbstractCauldronBlock) {
            return cauldron(car, player, hand, slot, state);
        }
        if (provider == null) return false;
        player.openMenu(provider);
        return true;
    }

    // ------------------------------------------------------------------ furnaces

    /** The working furnace (or smoker, blast furnace) on block {@code slot}, made from its saved data when first needed. */
    static BlockEntity live(TrainCar car, int slot) {
        if (car.live[slot] != null) return car.live[slot];
        BlockState state = car.block(slot);
        BlockPos pos = nowhere(car);
        BlockEntity be;
        if (state.is(Blocks.FURNACE)) be = new CarFurnaceBlockEntity(pos, state, car);
        else if (state.is(Blocks.SMOKER)) be = new CarSmokerBlockEntity(pos, state, car);
        else if (state.is(Blocks.BLAST_FURNACE)) be = new CarBlastFurnaceBlockEntity(pos, state, car);
        else return null;
        be.setLevel(car.level());
        if (car.blockData[slot] != null) be.loadWithComponents(car.blockData[slot], car.level().registryAccess());
        car.live[slot] = be;
        return be;
    }

    /** Keeps the furnaces on a built car burning, and shows them lit while they burn. */
    static void tick(TrainCar car) {
        if (!(car.level() instanceof ServerLevel level) || !dev.travelboy.travelersrailways.config.RailConfig.WORK_BLOCKS.get()) return;
        for (int i = 0; i < TrainCar.SLOTS; i++) {
            BlockState state = car.block(i);
            if (!(state.getBlock() instanceof AbstractFurnaceBlock)) continue;
            BlockEntity be = live(car, i);
            if (!(be instanceof AbstractFurnaceBlockEntity furnace)) continue;
            AbstractFurnaceBlockEntity.serverTick(level, be.getBlockPos(), state, furnace);
            if (level.getGameTime() % 10 == 0) {
                boolean lit = be.saveWithoutMetadata(level.registryAccess()).getShort("BurnTime") > 0;
                if (state.getValue(BlockStateProperties.LIT) != lit) car.setBlock(i, state.setValue(BlockStateProperties.LIT, lit));
            }
        }
    }

    /** Writes the working furnaces back into the car's saved block data (before saving or taking the train apart). */
    static void flush(TrainCar car) {
        if (car.level().isClientSide) return;
        for (int i = 0; i < TrainCar.SLOTS; i++) {
            if (car.live[i] != null) car.blockData[i] = car.live[i].saveWithFullMetadata(car.level().registryAccess());
        }
    }

    // ------------------------------------------------------------------ composter and cauldron

    private static boolean compost(TrainCar car, Player player, InteractionHand hand, int slot, BlockState state) {
        int lvl = state.getValue(ComposterBlock.LEVEL);
        ItemStack held = player.getItemInHand(hand);
        if (lvl == 8) {
            if (!player.getInventory().add(new ItemStack(Items.BONE_MEAL))) car.spawnAtLocation(new ItemStack(Items.BONE_MEAL));
            car.setBlock(slot, state.setValue(ComposterBlock.LEVEL, 0));
            car.level().playSound(null, car.blockPosition(), SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1f, 1f);
            return true;
        }
        float chance = ComposterBlock.COMPOSTABLES.getFloat(held.getItem());
        if (lvl >= 7 || chance <= 0) return false;
        boolean rise = lvl == 0 && chance > 0 || car.level().getRandom().nextDouble() < chance;
        if (rise) {
            int next = lvl + 1 >= 7 ? 8 : lvl + 1; // ready at once: the bone meal is there to take
            car.setBlock(slot, state.setValue(ComposterBlock.LEVEL, next));
        }
        car.level().playSound(null, car.blockPosition(), rise ? SoundEvents.COMPOSTER_FILL_SUCCESS : SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 1f, 1f);
        if (!player.getAbilities().instabuild) held.shrink(1);
        return true;
    }

    private static void give(Player player, InteractionHand hand, ItemStack held, ItemStack result) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, result));
    }

    private static boolean cauldron(TrainCar car, Player player, InteractionHand hand, int slot, BlockState state) {
        ItemStack held = player.getItemInHand(hand);
        var sound = car.level();
        BlockPos at = car.blockPosition();
        if (state.is(Blocks.CAULDRON)) {
            if (held.is(Items.WATER_BUCKET)) {
                car.setBlock(slot, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                give(player, hand, held, new ItemStack(Items.BUCKET));
                sound.playSound(null, at, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            if (held.is(Items.LAVA_BUCKET)) {
                car.setBlock(slot, Blocks.LAVA_CAULDRON.defaultBlockState());
                give(player, hand, held, new ItemStack(Items.BUCKET));
                sound.playSound(null, at, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            if (isWaterBottle(held)) {
                car.setBlock(slot, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
                give(player, hand, held, new ItemStack(Items.GLASS_BOTTLE));
                sound.playSound(null, at, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            return false;
        }
        if (state.is(Blocks.WATER_CAULDRON)) {
            int lvl = state.getValue(LayeredCauldronBlock.LEVEL);
            if (held.is(Items.BUCKET) && lvl == 3) {
                car.setBlock(slot, Blocks.CAULDRON.defaultBlockState());
                give(player, hand, held, new ItemStack(Items.WATER_BUCKET));
                sound.playSound(null, at, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            if (held.is(Items.GLASS_BOTTLE)) {
                car.setBlock(slot, lvl <= 1 ? Blocks.CAULDRON.defaultBlockState() : state.setValue(LayeredCauldronBlock.LEVEL, lvl - 1));
                give(player, hand, held, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                sound.playSound(null, at, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            if (isWaterBottle(held) && lvl < 3) {
                car.setBlock(slot, state.setValue(LayeredCauldronBlock.LEVEL, lvl + 1));
                give(player, hand, held, new ItemStack(Items.GLASS_BOTTLE));
                sound.playSound(null, at, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
            return false;
        }
        if (state.is(Blocks.LAVA_CAULDRON) && held.is(Items.BUCKET)) {
            car.setBlock(slot, Blocks.CAULDRON.defaultBlockState());
            give(player, hand, held, new ItemStack(Items.LAVA_BUCKET));
            sound.playSound(null, at, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 1f, 1f);
            return true;
        }
        return false;
    }

    private static boolean isWaterBottle(ItemStack s) {
        PotionContents pc = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        return s.is(Items.POTION) && pc != null && pc.is(Potions.WATER);
    }

    // ------------------------------------------------------------------ work block screens and furnaces on a car
    // Named classes rather than anonymous ones: javac can reject an anonymous subclass of a vanilla class when the
    // mapped constructor's parameter names clash with captured variables (it failed that way on CI).
    // Each one stays usable only while the player is near the car.

    static final class CarCraftingMenu extends CraftingMenu {
        private final TrainCar trainCar;
        CarCraftingMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarAnvilMenu extends AnvilMenu {
        private final TrainCar trainCar;
        CarAnvilMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarSmithingMenu extends SmithingMenu {
        private final TrainCar trainCar;
        CarSmithingMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarGrindstoneMenu extends GrindstoneMenu {
        private final TrainCar trainCar;
        CarGrindstoneMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarStonecutterMenu extends StonecutterMenu {
        private final TrainCar trainCar;
        CarStonecutterMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarLoomMenu extends LoomMenu {
        private final TrainCar trainCar;
        CarLoomMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarCartographyTableMenu extends CartographyTableMenu {
        private final TrainCar trainCar;
        CarCartographyTableMenu(int windowId, Inventory playerInventory, ContainerLevelAccess levelAccess, TrainCar trainCar) {
            super(windowId, playerInventory, levelAccess);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarFurnaceBlockEntity extends FurnaceBlockEntity {
        private final TrainCar trainCar;
        CarFurnaceBlockEntity(BlockPos blockPos, BlockState blockState, TrainCar trainCar) {
            super(blockPos, blockState);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarSmokerBlockEntity extends SmokerBlockEntity {
        private final TrainCar trainCar;
        CarSmokerBlockEntity(BlockPos blockPos, BlockState blockState, TrainCar trainCar) {
            super(blockPos, blockState);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }

    static final class CarBlastFurnaceBlockEntity extends BlastFurnaceBlockEntity {
        private final TrainCar trainCar;
        CarBlastFurnaceBlockEntity(BlockPos blockPos, BlockState blockState, TrainCar trainCar) {
            super(blockPos, blockState);
            this.trainCar = trainCar;
        }
        @Override public boolean stillValid(Player player) { return near(trainCar, player); }
    }
}
