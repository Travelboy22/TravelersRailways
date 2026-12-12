package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.stock.StockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Putting a minecart, a Traveler's Railways vehicle, or another mod's cart down on a curve piece, anywhere along it
 * (not only on its end blocks, the only rail blocks a curve has).
 */
public final class CurveVehicles {
    private CurveVehicles() {}

    /**
     * An item that puts a cart on a rail when used on one: a minecart of any kind, a Traveler's Railways vehicle, or
     * (going by its name) another mod's cart, wagon or locomotive.
     */
    public static boolean isVehicleItem(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof net.minecraft.world.item.MinecartItem || item instanceof StockItem) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        String path = id.getPath();
        if (id.getNamespace().equals("minecraft")) return false;
        return path.contains("cart") || path.contains("locomotive") || path.contains("wagon") || path.contains("tender")
            || path.contains("coach") || path.endsWith("_car") || path.contains("_car_");
    }

    /**
     * The player right-clicked section {@code section} of the piece between {@code owner} and {@code other} holding a
     * vehicle: put it down there, on the curve, facing the way the player looks along the track.
     */
    public static boolean place(ServerLevel level, BlockPos owner, BlockPos other, int section, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isVehicleItem(stack)) return false;
        if (!(level.getBlockEntity(owner) instanceof TrackAnchorBlockEntity a)) return false;
        Connection c = a.connectionTo(other);
        if (c == null || !c.ownedBy(owner) || c.hasGap(section)) return false;
        CurveGeometry g = c.geometry(owner);
        double[] r = Curves.sectionRange(owner, c, section);
        double s = (r[0] + r[1]) / 2;
        Vec3 t = g.tangentAt(s), look = player.getLookAngle();
        boolean forward = t.x * look.x + t.z * look.z >= 0;
        if (stack.getItem() instanceof StockItem stock) return stock.placeOnCurve(level, owner, c, s, forward, player, stack);
        return placeAnyCart(level, owner, other, g, s, player, hand, look);
    }

    /**
     * Which way round a kind of cart faces the way it goes, as the difference between its yaw and the angle of its
     * direction of travel: vanilla carts (and the many carts built on them) +180, Railcraft locomotives 0, Little
     * Logistics +90. A cart just put down hasn't been turned along any track yet, so this decides how it faces.
     */
    static float facingOffset(AbstractMinecart cart) {
        String cls = cart.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        if (cls.contains("littlelogistics") || cls.contains("murad")) return 90;
        if (cls.contains("railcraft") && cls.contains("locomotive")) return 0;
        return 180;
    }

    /** A cart being put down on a curve this moment: where it goes, and the way it goes. */
    private record Pending(Vec3 at, Vec3 travel) {}
    @org.jetbrains.annotations.Nullable private static Pending pending;

    /**
     * A cart joining the world while one is being put down on a curve: it starts out right there on the track,
     * facing along it, before any player is told about it (it doesn't slide over from where the item put it).
     */
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        Pending p = pending;
        if (p == null || event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractMinecart cart)) return;
        if (cart.position().distanceToSqr(p.at()) > 9) return;
        float yaw = (float) Math.toDegrees(Math.atan2(p.travel().z, p.travel().x)) + facingOffset(cart);
        cart.moveTo(p.at().x, p.at().y, p.at().z, net.minecraft.util.Mth.wrapDegrees(yaw), 0);
        cart.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * Any other cart item: it is used on a rail where the track runs (the end block itself, near a curve's end, or
     * else a rail block made for the moment, seen by nobody and gone again the same tick), the way it would be used
     * on any rail; the cart it puts down starts out on the curve and rides it.
     */
    private static boolean placeAnyCart(ServerLevel level, BlockPos owner, BlockPos other, CurveGeometry g, double s, Player player,
                                        InteractionHand hand, Vec3 look) {
        Vec3 p = g.pointAt(s), t = g.tangentAt(s);
        Vec3 travel = new Vec3(t.x, 0, t.z).normalize();
        if (travel.dot(look) < 0) travel = travel.scale(-1);
        BlockPos at = BlockPos.containing(p.x, p.y + 0.05, p.z);
        BlockState was = level.getBlockState(at);
        boolean rail = was.is(net.minecraft.tags.BlockTags.RAILS);
        if (!rail && !was.isAir()) {
            // the track runs through a block that is taken (a joint of the curve, say): the passing rail can go just
            // above it, since the cart starts out on the track wherever the item would put it
            at = at.above();
            was = level.getBlockState(at);
            if (!was.isAir()) return false;
        }
        RailShape shape = Math.abs(t.x) > Math.abs(t.z) ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
        AABB around = new AABB(at).inflate(2);
        Set<UUID> before = new HashSet<>();
        for (AbstractMinecart m : level.getEntitiesOfClass(AbstractMinecart.class, around)) before.add(m.getUUID());
        // no neighbour updates, nothing sent to players: the rail is never seen
        if (!rail) level.setBlock(at, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape), Block.UPDATE_KNOWN_SHAPE);
        pending = new Pending(p, travel);
        try {
            ItemStack stack = player.getItemInHand(hand);
            stack.useOn(new UseOnContext(player, hand, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        } finally {
            pending = null;
            if (!rail) level.setBlock(at, was, Block.UPDATE_KNOWN_SHAPE);
        }
        boolean placed = false;
        CurveRiding.PieceKey key = CurveRiding.PieceKey.of(owner, other);
        for (AbstractMinecart m : level.getEntitiesOfClass(AbstractMinecart.class, around)) {
            if (before.contains(m.getUUID())) continue;
            m.setDeltaMovement(Vec3.ZERO);
            CurveRiding.attach(level, m, key, travel);
            placed = true;
        }
        return placed;
    }
}
