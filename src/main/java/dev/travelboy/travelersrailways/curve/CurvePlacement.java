package dev.travelboy.travelersrailways.curve;

import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.block.TrackAnchorBlock;
import dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity;
import dev.travelboy.travelersrailways.rail.RailGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Create-style placement with rails in hand: right-click the end of a rail to start, then right-click where the
 * track should arrive (looking the way it should continue; sneak flips it). Sneak + right-click the air cancels.
 * The same code computes the preview on the client and the real placement on the server.
 */
public final class CurvePlacement {
    private CurvePlacement() {}

    public record End(BlockPos pos, EndDir dir) {}

    /** What the second click would build: the target end, and why it can't be built (null if it can). */
    public record Plan(End start, End target, @Nullable CurveGeometry geometry, @Nullable Component problem, int cost) {}

    public static boolean isRailItem(ItemStack stack) {
        var t = dev.travelboy.travelersrailways.api.RailTypes.byItem(stack);
        return t != null && t.curves;
    }

    /** The kind of rail the player lays with the item in their main hand (plain rail if it isn't one). */
    public static dev.travelboy.travelersrailways.api.RailType heldType(Player player) {
        var t = dev.travelboy.travelersrailways.api.RailTypes.byItem(player.getMainHandItem());
        return t == null ? dev.travelboy.travelersrailways.api.RailTypes.RAIL : t;
    }

    // ------------------------------------------------------------------ selection stored on the held stack

    @Nullable
    public static End selection(ItemStack stack) {
        CompoundTag t = stack.getTag() == null || !stack.getTag().contains("curve_start") ? null : stack.getTag().getCompound("curve_start");
        if (t == null) return null;
        EndDir d = EndDir.byName(t.getString("dir"));
        return d == null ? null : new End(BlockPos.of(t.getLong("pos")), d);
    }

    /** Clicks this soon after choosing the start are ignored (a held or double click must not build or cancel). */
    private static final int SETTLE_TICKS = 6;

    private static boolean settling(ItemStack stack, Level level) {
        CompoundTag t = stack.getTag() == null || !stack.getTag().contains("curve_start") ? null : stack.getTag().getCompound("curve_start");
        return t != null && level.getGameTime() - t.getLong("time") < SETTLE_TICKS;
    }

    static void select(ItemStack stack, @Nullable End end) {
        select(stack, end, 0);
    }

    static void select(ItemStack stack, @Nullable End end, long time) {
        if (end == null) {
            stack.removeTagKey("curve_start");
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putLong("pos", end.pos().asLong());
        t.putString("dir", end.dir().name());
        t.putLong("time", time);
        stack.getOrCreateTag().put("curve_start", t);
    }

    // ------------------------------------------------------------------ choosing the ends

    /** A rail the player clicked as the start, and the way the new piece leaves it; null if it can't start there. */
    @Nullable
    public static End startFrom(Level level, BlockPos pos, Player player) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof TrackAnchorBlock && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            var list = be.connections();
            if (list.size() != 1) return null;
            EndDir free = list.get(0).mine().opposite();
            return be.canAdd(free) ? new End(pos.immutable(), free) : null;
        }
        if (Curves.plainType(s) == null) return null;
        RailShape shape = Curves.plainShape(s);
        Direction a, b;
        if (shape == RailShape.NORTH_SOUTH) { a = Direction.NORTH; b = Direction.SOUTH; }
        else if (shape == RailShape.EAST_WEST) { a = Direction.EAST; b = Direction.WEST; }
        else return null;
        boolean aUsed = RailGeometry.next(level, pos, a, false) != null;
        boolean bUsed = RailGeometry.next(level, pos, b, false) != null;
        Direction pick;
        if (aUsed != bUsed) pick = aUsed ? b : a; // the open end of a line of rails
        else {
            Vec3 look = player.getLookAngle();
            pick = look.x * a.getStepX() + look.z * a.getStepZ() >= 0 ? a : b;
        }
        return new End(pos.immutable(), EndDir.of(pick));
    }

    /** Where the second click points: the end of another rail, or a free spot with the direction the player faces. */
    @Nullable
    public static End targetFrom(Level level, BlockHitResult hit, Player player, End start) {
        // the exact end of a cut-short piece has no rail block to aim at: aiming close to it is enough
        End loose = Curves.looseEndNear(level, hit.getLocation(), 1.5, start.pos());
        if (loose == null) loose = Curves.joinTarget(level, start, hit.getLocation(), heldType(player));
        if (loose != null) return loose;
        BlockPos pos = hit.getBlockPos();
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof TrackAnchorBlock && level.getBlockEntity(pos) instanceof TrackAnchorBlockEntity be) {
            var list = be.connections();
            if (list.size() != 1) return null;
            return new End(pos.immutable(), list.get(0).mine().opposite());
        }
        if (Curves.plainType(s) != null) {
            RailShape shape = Curves.plainShape(s);
            Vec3 back = Vec3.atCenterOf(start.pos()).subtract(Vec3.atCenterOf(pos));
            EndDir d = shape == RailShape.NORTH_SOUTH ? (back.z < 0 ? EndDir.N : EndDir.S) : (back.x < 0 ? EndDir.W : EndDir.E);
            return new End(pos.immutable(), d);
        }
        // aiming a little off an existing end of track: that end, not a new end block right beside it
        End near = Curves.endNear(level, hit.getLocation(), start, heldType(player));
        if (near != null) return near;
        BlockPos at = s.canBeReplaced() ? pos : pos.relative(hit.getDirection());
        Vec3 look = player.getLookAngle();
        EndDir facing = EndDir.nearest(look.x, look.z);
        return new End(at.immutable(), player.isShiftKeyDown() ? facing : facing.opposite());
    }

    public static double range() {
        int max = RailSettings.curveMaxLength();
        for (var t : dev.travelboy.travelersrailways.api.RailTypes.all()) if (t.curves) max = Math.max(max, t.maxLength());
        return max + 4;
    }

    /** The block the player is pointing at for the second click (further than normal reach). */
    @Nullable
    public static BlockHitResult pick(Player player, float partialTick) {
        HitResult r = player.pick(range(), partialTick, false);
        return r instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b : null;
    }

    public static Plan plan(Level level, Player player, End start, @Nullable BlockHitResult hit) {
        if (hit == null) return new Plan(start, null, null, Component.translatable("travelersrailways.curve.no_target"), 0);
        return planTo(level, player, start, targetFrom(level, hit, player, start));
    }

    public static Plan planTo(Level level, Player player, End start, @Nullable End target) {
        if (target == null) return new Plan(start, null, null, Component.translatable("travelersrailways.curve.bad_target"), 0);
        if (target.pos().equals(start.pos())) return new Plan(start, target, null, Component.translatable("travelersrailways.curve.same_block"), 0);
        CurveGeometry g = Curves.geometry(level, start.pos(), start.dir(), target.pos(), target.dir());
        var type = heldType(player);
        var straight = Curves.straightRun(level, start.pos(), start.dir(), target.pos(), target.dir(), type);
        Component problem;
        int cost;
        if (straight != null) {
            // a straight, level run on solid ground: plain rail blocks, one per block
            problem = straight.isEmpty() ? Component.translatable("travelersrailways.curve.same_block") : null;
            cost = straight.size();
        } else {
            problem = Curves.check(level, start.pos(), start.dir(), target.pos(), target.dir(), type);
            cost = Curves.cost(level, start.pos(), start.dir(), target.pos(), target.dir(), type);
        }
        if (problem == null && !player.getAbilities().instabuild) {
            Item item = type.item();
            int have = player.getInventory().clearOrCountMatchingItems(st -> st.is(item), 0, player.inventoryMenu.getCraftSlots());
            if (have < cost) problem = Component.translatable("travelersrailways.curve.not_enough", cost, item.getDescription());
        }
        return new Plan(start, target, g, problem, cost);
    }

    // ------------------------------------------------------------------ clicks

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!isRailItem(stack)) return;
        Player player = event.getEntity();
        End sel = selection(stack);
        if (sel == null) {
            End start = startFrom(event.getLevel(), event.getPos(), player);
            if (start == null) return; // normal rail placement
            consume(event);
            if (!event.getLevel().isClientSide) {
                select(stack, start, event.getLevel().getGameTime());
                player.displayClientMessage(Component.translatable("travelersrailways.curve.started"), true);
                event.getLevel().playSound(null, start.pos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
            }
            return;
        }
        consume(event);
        if (event.getLevel().isClientSide && !settling(stack, event.getLevel())) dev.travelboy.travelersrailways.client.ClientHooks.placePreviewedCurve();
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!isRailItem(stack)) return;
        End sel = selection(stack);
        if (sel == null) return;
        Player player = event.getEntity();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (settling(stack, event.getLevel())) return;
        if (player.isShiftKeyDown() && pick(player, 1f) == null) {
            if (!event.getLevel().isClientSide) {
                select(stack, null);
                player.displayClientMessage(Component.translatable("travelersrailways.curve.cancelled"), true);
            }
            return;
        }
        if (event.getLevel().isClientSide) dev.travelboy.travelersrailways.client.ClientHooks.placePreviewedCurve();
    }

    /** Forgets the chosen start of a curve (left-click, or sneak and right-click the air). */
    public static void cancel(Player player, ItemStack stack) {
        if (!isRailItem(stack) || selection(stack) == null) return;
        select(stack, null);
        player.displayClientMessage(Component.translatable("travelersrailways.curve.cancelled"), true);
    }

    /** Left-clicking a block while laying a curve cancels the curve instead of breaking the block. */
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!isRailItem(stack) || selection(stack) == null) return;
        event.setCanceled(true);
        if (!event.getLevel().isClientSide && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) cancel(event.getEntity(), stack);
    }

    /** Left-clicking the air while laying a curve (client only): ask the server to cancel it. */
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        ItemStack stack = event.getItemStack();
        if (isRailItem(stack) && selection(stack) != null)
            dev.travelboy.travelersrailways.network.ModNetwork.CHANNEL.sendToServer(new dev.travelboy.travelersrailways.network.ModNetwork.CancelCurve());
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    /**
     * Second click, on the server: build the piece to the target the client previewed (re-checked here),
     * or say why not.
     */
    public static boolean finish(Level level, Player player, ItemStack stack, End start, End target) {
        if (!startStillValid(level, start)) {
            select(stack, null);
            player.displayClientMessage(Component.translatable("travelersrailways.curve.start_gone"), true);
            return false;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(target.pos())) > range() + 2) return false;
        Plan plan = planTo(level, player, start, target);
        if (plan.problem() != null) {
            if (plan.target() != null && plan.target().pos().equals(start.pos())) select(stack, null); // clicked the start again: cancel
            player.displayClientMessage(plan.problem(), true);
            return false;
        }
        var type = heldType(player);
        Item item = type.item();
        select(stack, null);
        var straight = Curves.straightRun(level, start.pos(), start.dir(), plan.target().pos(), plan.target().dir(), type);
        if (straight != null) {
            // plain rails: each one can be broken, replaced or turned into a station on its own
            Curves.layStraight(level, straight, start.dir(), type);
            if (!player.getAbilities().instabuild) {
                player.getInventory().clearOrCountMatchingItems(st -> st.is(item), plan.cost(), player.inventoryMenu.getCraftSlots());
            }
            level.playSound(null, plan.target().pos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1f);
            player.displayClientMessage(Component.translatable("travelersrailways.curve.built_straight", plan.cost()), true);
            return true;
        }
        boolean joining = Curves.isCutEnd(level, start) && Curves.isCutEnd(level, plan.target());
        CurveGeometry g = Curves.create(level, start.pos(), start.dir(), plan.target().pos(), plan.target().dir(), type);
        if (g == null) {
            player.displayClientMessage(Component.translatable("travelersrailways.curve.failed"), true);
            return false;
        }
        if (!player.getAbilities().instabuild) {
            player.getInventory().clearOrCountMatchingItems(st -> st.is(item), plan.cost(), player.inventoryMenu.getCraftSlots());
        }
        dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "curve_built");
        if (Math.abs(g.p0.y - g.p3.y) > 0.5) dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "slope_built");
        level.playSound(null, plan.target().pos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1f);
        player.displayClientMessage(joining ? Component.translatable("travelersrailways.curve.joined", plan.cost())
            : Component.translatable("travelersrailways.curve.built", String.format(java.util.Locale.ROOT, "%.1f", g.length), plan.cost()), true);
        return true;
    }

    private static boolean startStillValid(Level level, End start) {
        return Curves.canAnchor(level, start.pos(), start.dir());
    }
}
