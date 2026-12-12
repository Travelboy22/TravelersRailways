package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.api.RailSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Turns Train Frames and the blocks built on them into a train, and a train back into blocks.
 * <p>
 * A built train is a straight row of framed rails. Each carries up to seven blocks in a T: one on the frame, then two
 * rows of three above it (left, middle and right of the track). A single plain rail between two frames is allowed: the cars on either side are then coupled with a gap.
 * Chests, barrels and other storage blocks keep their items, which can be reached from the train and by hoppers.
 */
public final class TrainAssembly {
    private TrainAssembly() {}

    public static final TagKey<Block> NOT_MOVABLE = TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("travelersrailways", "not_train_movable"));
    private static final int FLAGS_REMOVE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int FLAGS_PLACE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    static boolean isFrame(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof FramedRailBlock;
    }

    private static boolean isGapRail(ServerLevel level, BlockPos pos, Direction.Axis axis) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof BaseRailBlock rail) || s.getBlock() instanceof FramedRailBlock) return false;
        RailShape shape = rail.getRailDirection(s, level, pos, null);
        return shape == (axis == Direction.Axis.Z ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST);
    }

    /** Can this block ride on a train? Air and fluids count as empty. */
    private static boolean empty(BlockState s) {
        return s.isAir() || s.getBlock() instanceof LiquidBlock;
    }

    private static boolean carryable(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.getDestroySpeed(level, pos) < 0) return false;
        if (s.getBlock() instanceof BaseRailBlock) return false;
        return !s.is(NOT_MOVABLE);
    }

    /** Where block {@code slot} of a car on frame {@code f} stands, with {@code right} the car's right-hand side. */
    /** Which of a car's seven block places are used: all of them, or (with wide cars off in the config) only the middle two. */
    static boolean slotUsed(int slot) {
        return slot == 0 || slot == 2 || dev.travelboy.travelersrailways.config.RailConfig.WIDE_CARS.get();
    }

    static BlockPos slotPos(BlockPos f, int slot, Direction right) {
        return f.above(TrainCar.SLOT_HEIGHT[slot]).relative(right, TrainCar.SLOT_LATERAL[slot]);
    }

    // ------------------------------------------------------------------ assembling

    public static boolean assemble(ServerLevel level, BlockPos controls, @Nullable Player player) {
        BlockState cs = level.getBlockState(controls);
        if (!(cs.getBlock() instanceof TrainControlsBlock)) return false;
        Direction facing = cs.getValue(TrainControlsBlock.FACING);
        BlockPos start = controls.below();
        if (!isFrame(level, start)) start = controls.below(2);
        if (!isFrame(level, start)) return fail(player, "travelersrailways.train.no_frame");
        RailShape startShape = level.getBlockState(start).getValue(FramedRailBlock.SHAPE);
        Direction.Axis axis = startShape == RailShape.NORTH_SOUTH ? Direction.Axis.Z : Direction.Axis.X;
        if (facing.getAxis() != axis) return fail(player, "travelersrailways.train.controls_facing");

        List<BlockPos> ahead = walk(level, start, facing, axis);
        List<BlockPos> behind = walk(level, start, facing.getOpposite(), axis);
        List<BlockPos> frames = new ArrayList<>();
        for (int i = ahead.size() - 1; i >= 0; i--) frames.add(ahead.get(i));
        frames.add(start);
        frames.addAll(behind);
        int max = RailSettings.trainMaxLength();
        if (frames.size() > max) return fail(player, Component.translatable("travelersrailways.train.too_long", frames.size(), max));

        Direction right = facing.getClockWise();
        for (BlockPos f : frames) {
            if (level.getBlockState(f).getValue(FramedRailBlock.SHAPE) != startShape) return fail(player, "travelersrailways.train.frames_line");
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                if (!slotUsed(slot)) continue;
                BlockPos p = slotPos(f, slot, right);
                BlockState s = level.getBlockState(p);
                if (!empty(s) && !carryable(level, p, s))
                    return fail(player, Component.translatable("travelersrailways.train.cannot_carry", s.getBlock().getName(), p.getX(), p.getY(), p.getZ()));
            }
        }

        if (!dev.travelboy.travelersrailways.api.RailEvents.assembling(level, controls, player, frames.size()))
            return fail(player, "travelersrailways.train.assembly_blocked");
        float yaw = (float) Math.toDegrees(Math.atan2(facing.getStepZ(), facing.getStepX()));
        List<TrainCar> cars = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        UUID vehicle = UUID.randomUUID();
        BlockPos prev = null;
        for (BlockPos f : frames) {
            if (prev != null && f.distManhattan(prev) > 1) vehicle = UUID.randomUUID();
            prev = f;
            Vec3 at = new Vec3(f.getX() + 0.5, f.getY() + 0.0625, f.getZ() + 0.5);
            TrainCar car = TrainCar.create(level, CarPart.FRAME, at);
            car.vehicleId = vehicle;
            int[] slots = new int[TrainCar.SLOTS];
            List<List<ItemStack>> cargo = new ArrayList<>();
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                BlockPos p = slotPos(f, slot, right);
                BlockState s = slotUsed(slot) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
                if (empty(s)) s = Blocks.AIR.defaultBlockState();
                NonNullList<ItemStack> items = NonNullList.create();
                int[] n = {0};
                car.blockData[slot] = s.isAir() ? null : capture(level, p, items, n);
                slots[slot] = n[0];
                cargo.add(items);
                car.setBlock(slot, s);
            }
            car.setSide(right);
            car.setCargo(slots, cargo);
            car.setBaseYaw(yaw);
            car.setOrientation(yaw, 0);
            cars.add(car);
            positions.add(at);
        }
        // take the blocks away (top first) and the frames off the rails
        for (BlockPos f : frames) {
            for (int slot = TrainCar.SLOTS - 1; slot >= 0; slot--) {
                if (!slotUsed(slot)) continue;
                BlockPos p = slotPos(f, slot, right);
                if (!empty(level.getBlockState(p))) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS_REMOVE);
            }
            BlockState fs = level.getBlockState(f);
            level.setBlock(f, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, fs.getValue(FramedRailBlock.SHAPE))
                .setValue(RailBlock.WATERLOGGED, fs.getValue(FramedRailBlock.WATERLOGGED)), FLAGS_PLACE);
        }
        for (BlockPos f : frames) {
            level.updateNeighborsAt(f, Blocks.AIR);
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) level.updateNeighborsAt(slotPos(f, slot, right), Blocks.AIR);
        }

        TrainRegistry.get(level).create(cars, TrainRegistry.offsetsAlong(positions), Trail.through(positions),
            new Vec3(facing.getStepX(), 0, facing.getStepZ()));
        for (TrainCar c : cars) level.addFreshEntity(c);
        level.playSound(null, controls, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1f, 0.8f);
        if (player != null) {
            player.displayClientMessage(Component.translatable("travelersrailways.train.assembled", cars.size()), true);
            dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "train_assembled");
        }
        return true;
    }

    /** Frames in a line from {@code from} (not included), allowing single plain rails between them. */
    private static List<BlockPos> walk(ServerLevel level, BlockPos from, Direction dir, Direction.Axis axis) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos p = from.relative(dir);
        for (int guard = 0; guard < 512; guard++) {
            if (isFrame(level, p)) {
                out.add(p);
                p = p.relative(dir);
            } else if (isGapRail(level, p, axis) && isFrame(level, p.relative(dir))) {
                p = p.relative(dir);
            } else break;
        }
        return out;
    }

    /** Saves a block entity's data; items of storage blocks go into {@code cargo}. The block is emptied so nothing drops. */
    @Nullable
    private static CompoundTag capture(ServerLevel level, BlockPos pos, NonNullList<ItemStack> cargo, int[] slots) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        if (be instanceof RandomizableContainerBlockEntity r) {
            r.unpackLootTable(null);
            Container c = (Container) be;
            for (int i = 0; i < c.getContainerSize(); i++) cargo.add(c.getItem(i).copy());
            slots[0] = c.getContainerSize();
            c.clearContent();
        }
        CompoundTag tag = be.saveWithFullMetadata(level.registryAccess());
        if (be instanceof Container c) c.clearContent();
        return tag;
    }

    // ------------------------------------------------------------------ taking apart

    /** Asks a built train to stop with its cars in the middle of their rails, then turns it back into blocks. */
    public static void requestDisassembly(ServerLevel level, Train train, Player player) {
        if (level.getGameTime() <= train.packOfferUntil) {
            // the second sneak-use after taking apart failed: pack the train up into items instead
            List<TrainCar> cars = train.resolve(level);
            if (cars != null) packUp(level, train, cars, player);
            return;
        }
        train.disassembler = player.getUUID();
        player.displayClientMessage(Component.translatable("travelersrailways.train.taking_apart"), true);
    }

    /**
     * Turns a built train into items where it stands: every block on it, the contents of its chests and other
     * storage, and its Train Frames. Used when it can't be put back as blocks (off the rails, on a curve, not on
     * plain rail, or blocked), so a train is never stuck.
     */
    public static boolean packUp(ServerLevel level, Train train, List<TrainCar> cars, @Nullable Player player) {
        for (TrainCar c : cars) if (c.part() != CarPart.FRAME) return fail(player, "travelersrailways.train.only_built");
        for (TrainCar c : cars) c.ejectPassengers();
        for (TrainCar c : cars) {
            CarWorkstations.flush(c);
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                BlockState s = c.block(slot);
                if (s.isAir()) continue;
                var item = s.getBlock().asItem();
                if (item != net.minecraft.world.item.Items.AIR) c.spawnAtLocation(new ItemStack(item));
            }
            net.minecraft.world.Containers.dropContents(level, c.blockPosition(), c);
            c.clearContent();
            c.spawnAtLocation(new ItemStack(StockRegistry.TRAIN_FRAME.get()));
        }
        train.packOfferUntil = 0;
        TrainRegistry.get(level).dissolve(train, cars);
        if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.packed"), true);
        level.playSound(null, cars.get(0).blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1f, 0.8f);
        return true;
    }

    /**
     * The track under a train is gone (a curve piece it was on was broken): the whole train breaks where it is.
     * A built car drops its blocks, the contents of its storage and its Train Frame; a locomotive, tender, wagon or
     * coach drops as its item, with its contents. Passengers get off. Nothing is lost.
     */
    public static void wreck(ServerLevel level, TrainCar any) {
        Train train = any.train();
        List<TrainCar> cars = train == null ? null : train.resolve(level);
        if (cars == null || cars.isEmpty()) cars = List.of(any);
        java.util.Set<java.util.UUID> vehiclesDropped = new java.util.HashSet<>();
        for (TrainCar c : cars) {
            if (c.isRemoved()) continue;
            c.ejectPassengers();
            if (c.part() == CarPart.FRAME) {
                CarWorkstations.flush(c);
                for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                    BlockState s = c.block(slot);
                    if (s.isAir()) continue;
                    var item = s.getBlock().asItem();
                    if (item != net.minecraft.world.item.Items.AIR) c.spawnAtLocation(new ItemStack(item));
                }
                c.spawnAtLocation(new ItemStack(StockRegistry.TRAIN_FRAME.get()));
            } else if (vehiclesDropped.add(c.vehicleId())) {
                c.spawnAtLocation(c.vehicleItem());
            }
            net.minecraft.world.Containers.dropContents(level, c.blockPosition(), c);
            c.clearContent();
        }
        level.playSound(null, any.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
        if (train != null) TrainRegistry.get(level).dissolve(train, cars);
        else for (TrainCar c : cars) c.discard();
    }

    /** Taking apart failed for a reason packing up gets round: say why, and offer to pack it up instead. */
    private static boolean offerPack(ServerLevel level, Train train, @Nullable Player player, Component reason) {
        train.packOfferUntil = level.getGameTime() + 100;
        return fail(player, Component.translatable("travelersrailways.train.pack_offer", reason));
    }

    public static boolean disassemble(ServerLevel level, Train train, List<TrainCar> cars, @Nullable Player player) {
        List<BlockPos> rails = new ArrayList<>();
        List<Rotation> rotations = new ArrayList<>();
        for (TrainCar c : cars) {
            if (c.part() != CarPart.FRAME) return fail(player, "travelersrailways.train.only_built");
            BlockPos rail = TrackScan.railPos(level, c);
            if (rail == null) return offerPack(level, train, player, Component.translatable("travelersrailways.train.not_on_rail"));
            BlockState rs = level.getBlockState(rail);
            if (!rs.is(Blocks.RAIL)) return offerPack(level, train, player, Component.translatable("travelersrailways.train.plain_rail", rail.getX(), rail.getY(), rail.getZ()));
            RailShape shape = rs.getValue(RailBlock.SHAPE);
            if (shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST)
                return offerPack(level, train, player, Component.translatable("travelersrailways.train.plain_rail", rail.getX(), rail.getY(), rail.getZ()));
            if (Math.abs(c.getX() - (rail.getX() + 0.5)) > 0.3 || Math.abs(c.getZ() - (rail.getZ() + 0.5)) > 0.3)
                return offerPack(level, train, player, Component.translatable("travelersrailways.train.not_aligned"));
            float turn = Mth.wrapDegrees(c.yaw() - c.baseYaw());
            int quarters = Math.round(turn / 90f);
            if (Math.abs(turn - quarters * 90f) > 8f) return offerPack(level, train, player, Component.translatable("travelersrailways.train.not_aligned"));
            Rotation rot = switch (Math.floorMod(quarters, 4)) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
            Direction right = rot.rotate(c.side());
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                if (c.block(slot).isAir()) continue;
                BlockPos at = slotPos(rail, slot, right);
                BlockState there = level.getBlockState(at);
                if (!there.isAir() && !there.canBeReplaced())
                    return offerPack(level, train, player, Component.translatable("travelersrailways.train.blocked", at.getX(), at.getY(), at.getZ()));
            }
            rails.add(rail);
            rotations.add(rot);
        }
        TrainRegistry reg = TrainRegistry.get(level);
        for (TrainCar c : cars) c.ejectPassengers();
        for (int i = 0; i < cars.size(); i++) {
            TrainCar c = cars.get(i);
            BlockPos rail = rails.get(i);
            BlockState rs = level.getBlockState(rail);
            level.setBlock(rail, StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, rs.getValue(RailBlock.SHAPE))
                .setValue(FramedRailBlock.WATERLOGGED, rs.getValue(RailBlock.WATERLOGGED)), Block.UPDATE_ALL);
            CarWorkstations.flush(c);
            NonNullList<ItemStack> items = c.items();
            Direction right = rotations.get(i).rotate(c.side());
            for (int slot = 0; slot < TrainCar.SLOTS; slot++)
                restore(level, slotPos(rail, slot, right), c.block(slot).rotate(rotations.get(i)), c.blockData[slot], items, c.regionStart(slot), c.blockSlots[slot]);
            for (int slot = 0; slot < TrainCar.SLOTS; slot++) {
                BlockPos at = slotPos(rail, slot, right);
                level.updateNeighborsAt(at, level.getBlockState(at).getBlock());
            }
        }
        reg.dissolve(train, cars);
        if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.taken_apart"), true);
        level.playSound(null, rails.get(0), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 0.8f);
        return true;
    }

    private static int restore(ServerLevel level, BlockPos pos, BlockState state, @Nullable CompoundTag data, NonNullList<ItemStack> items,
                               int from, int slots) {
        if (state.isAir()) return from;
        level.setBlock(pos, state, FLAGS_PLACE);
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && data != null) {
            CompoundTag tag = data.copy();
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            be.loadWithComponents(tag, level.registryAccess());
            be.setChanged();
        }
        if (be instanceof Container c && slots > 0) {
            for (int i = 0; i < slots && from + i < items.size() && i < c.getContainerSize(); i++) c.setItem(i, items.get(from + i).copy());
            be.setChanged();
        }
        return from + slots;
    }

    private static boolean fail(@Nullable Player player, String key) {
        return fail(player, Component.translatable(key));
    }

    private static boolean fail(@Nullable Player player, Component message) {
        if (player != null) player.displayClientMessage(message, true);
        return false;
    }
}
