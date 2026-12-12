package dev.travelboy.travelersrailways.stock;

import dev.travelboy.travelersrailways.rail.RailGeometry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Places a ready-made vehicle on a straight rail, facing the way the player looks. A vehicle placed right next to
 * the end of another Traveler's Railways train is coupled to it.
 */
public class StockItem extends Item {
    public final StockKind kind;

    public StockItem(Properties props, StockKind kind) {
        super(props);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BaseRailBlock rail)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Player player = ctx.getPlayer();
        RailShape shape = rail.getRailDirection(state, level, pos, null);
        Direction look = ctx.getHorizontalDirection();
        Direction forward = straightForward(shape, look);
        if (forward == null) {
            if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.place_straight"), true);
            return InteractionResult.FAIL;
        }
        List<BlockPos> spots = spots((ServerLevel) level, pos, forward, kind.parts.size());
        if (spots == null) {
            if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.place_room", kind.parts.size()), true);
            return InteractionResult.FAIL;
        }
        place((ServerLevel) level, kind, spots, forward, StockStyle.get(ctx.getItemInHand()));
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        if (player != null) dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "stock_placed");
        return InteractionResult.CONSUME;
    }

    /** Places the vehicle's cars on the given rails (front first) and couples it to a train it touches. */
    public static List<TrainCar> place(ServerLevel level, StockKind kind, List<BlockPos> spots, Direction forward) {
        return place(level, kind, spots, forward, 0);
    }

    /** As above, with the vehicle's look set before anyone sees it. */
    public static List<TrainCar> place(ServerLevel level, StockKind kind, List<BlockPos> spots, Direction forward, int style) {
        List<TrainCar> cars = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        java.util.UUID vehicle = java.util.UUID.randomUUID();
        float yaw = (float) Math.toDegrees(Math.atan2(forward.getStepZ(), forward.getStepX()));
        for (int i = 0; i < kind.parts.size(); i++) {
            BlockPos p = spots.get(i);
            Vec3 at = new Vec3(p.getX() + 0.5, p.getY() + 0.0625, p.getZ() + 0.5);
            TrainCar car = TrainCar.create(level, kind.parts.get(i), at);
            car.vehicleId = vehicle;
            car.setStyle(style);
            car.setOrientation(yaw, 0);
            cars.add(car);
            positions.add(at);
        }
        TrainRegistry reg = TrainRegistry.get(level);
        reg.create(cars, TrainRegistry.offsetsAlong(positions), Trail.through(positions),
            new Vec3(forward.getStepX(), 0, forward.getStepZ()));
        for (TrainCar c : cars) level.addFreshEntity(c);
        // couple to a train standing right in front or right behind
        TrainCar touching = carAt(level, spots.get(0).relative(forward), cars);
        if (touching == null) touching = carAt(level, spots.get(spots.size() - 1).relative(forward.getOpposite()), cars);
        if (touching != null) reg.couple(level, cars.get(0), touching);
        return cars;
    }

    @Nullable
    private static TrainCar carAt(ServerLevel level, BlockPos pos, List<TrainCar> except) {
        for (TrainCar c : level.getEntitiesOfClass(TrainCar.class, new AABB(pos).inflate(-0.1, 0.5, -0.1))) {
            if (!except.contains(c) && !c.isRemoved()) return c;
        }
        return null;
    }

    /** The way along a straight flat rail closest to where the player looks, or null for other shapes. */
    @Nullable
    static Direction straightForward(RailShape shape, Direction look) {
        if (shape == RailShape.NORTH_SOUTH) return look.getAxis() == Direction.Axis.Z ? look : null;
        if (shape == RailShape.EAST_WEST) return look.getAxis() == Direction.Axis.X ? look : null;
        return null;
    }

    /** {@code count} free straight rails from {@code front} backwards, or null. */
    @Nullable
    static List<BlockPos> spots(ServerLevel level, BlockPos front, Direction forward, int count) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos p = front;
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                RailGeometry.Step step = RailGeometry.next(level, p, forward.getOpposite(), false);
                if (step == null || step.pos().getY() != front.getY()) return null;
                p = step.pos();
            }
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof BaseRailBlock r)) return null;
            RailShape shape = r.getRailDirection(s, level, p, null);
            if (straightForward(shape, forward) == null) return null;
            if (!level.getEntitiesOfClass(AbstractMinecart.class, new AABB(p).inflate(-0.1, 0.5, -0.1)).isEmpty()) return null;
            out.add(p);
        }
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level ctx, List<Component> tooltip, TooltipFlag flag) {
        StockStyle.tooltip(StockStyle.get(stack), kind, tooltip);
        dev.travelboy.travelersrailways.item.Details.add(tooltip, Component.translatable("item.travelersrailways." + kind.id + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItemSameTags(oldStack, newStack);
    }
}
