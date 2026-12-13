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
    /** A modpack's own vehicle (see {@link StockVariant}), or null for the standard one. */
    @Nullable public final StockVariant variant;

    public StockItem(Properties props, StockKind kind) {
        super(props);
        this.kind = kind;
        this.variant = null;
    }

    public StockItem(Properties props, StockVariant variant) {
        super(props);
        this.kind = variant.kind;
        this.variant = variant;
        variant.item = this;
    }

    @Override
    public Component getName(ItemStack stack) {
        if (variant != null && variant.name != null && !net.minecraft.locale.Language.getInstance().has(getDescriptionId()))
            return Component.literal(variant.name);
        return super.getName(stack);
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
        place((ServerLevel) level, kind, spots, forward, StockStyle.get(ctx.getItemInHand()), variant);
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        if (player != null) dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "stock_placed");
        return InteractionResult.CONSUME;
    }

    /**
     * Places the vehicle on a curve piece (seen from {@code from}), its front car at distance {@code s} along it and
     * the rest behind, facing {@code forward} along the piece (true: the way away from {@code from}). False, with a
     * message, if it doesn't fit there.
     */
    public boolean placeOnCurve(ServerLevel level, BlockPos from, dev.travelboy.travelersrailways.curve.Connection c, double s, boolean forward,
                                @Nullable Player player, ItemStack stack) {
        var g = c.geometry(from);
        int n = kind.parts.size();
        double step = forward ? -1 : 1; // the cars behind the front one
        List<Vec3> positions = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double si = s + step * i;
            if (si < 0.5 || si > g.length - 0.5) {
                if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.place_room", n), true);
                return false;
            }
            Vec3 p = g.pointAt(si);
            if (!level.getEntitiesOfClass(AbstractMinecart.class, new AABB(p, p).inflate(0.6)).isEmpty()) {
                if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.train.place_room", n), true);
                return false;
            }
            positions.add(p);
        }
        Vec3 t = g.tangentAt(s);
        Vec3 fwd = new Vec3(t.x, 0, t.z).normalize().scale(forward ? 1 : -1);
        List<TrainCar> cars = new ArrayList<>();
        java.util.UUID vehicle = java.util.UUID.randomUUID();
        int style = StockStyle.get(stack);
        for (int i = 0; i < n; i++) {
            Vec3 ti = g.tangentAt(s + step * i);
            Vec3 dir = new Vec3(ti.x, 0, ti.z).normalize().scale(forward ? 1 : -1);
            TrainCar car = TrainCar.create(level, kind.parts.get(i), positions.get(i));
            car.vehicleId = vehicle;
            car.setStyle(style);
            car.setVariant(variant);
            car.setOrientation((float) Math.toDegrees(Math.atan2(dir.z, dir.x)), 0);
            cars.add(car);
        }
        TrainRegistry.get(level).create(cars, TrainRegistry.offsetsAlong(positions), Trail.through(positions), fwd);
        for (TrainCar car : cars) level.addFreshEntity(car);
        var key = dev.travelboy.travelersrailways.curve.CurveRiding.PieceKey.of(from, c.other());
        dev.travelboy.travelersrailways.curve.CurveRiding.attach(level, cars.get(0), key, fwd);
        for (int i = 1; i < cars.size(); i++) dev.travelboy.travelersrailways.curve.CurveRiding.setFollowerPiece(cars.get(i), key);
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        if (player != null) dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "stock_placed");
        return true;
    }

    /** Places the vehicle's cars on the given rails (front first) and couples it to a train it touches. */
    public static List<TrainCar> place(ServerLevel level, StockKind kind, List<BlockPos> spots, Direction forward) {
        return place(level, kind, spots, forward, 0);
    }

    /** As above, with the vehicle's look set before anyone sees it. */
    public static List<TrainCar> place(ServerLevel level, StockKind kind, List<BlockPos> spots, Direction forward, int style) {
        return place(level, kind, spots, forward, style, null);
    }

    /** As above, for a modpack's own vehicle (null: the standard one). */
    public static List<TrainCar> place(ServerLevel level, StockKind kind, List<BlockPos> spots, Direction forward, int style, @Nullable StockVariant variant) {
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
            car.setVariant(variant);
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
        Component details = variant != null && variant.description != null ? Component.literal(variant.description)
            : Component.translatable("item.travelersrailways." + kind.id + ".tooltip");
        dev.travelboy.travelersrailways.item.Details.add(tooltip, details.copy().withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItemSameTags(oldStack, newStack);
    }
}
