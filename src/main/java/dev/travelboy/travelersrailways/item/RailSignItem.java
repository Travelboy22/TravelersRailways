package dev.travelboy.travelersrailways.item;

import dev.travelboy.travelersrailways.block.JunctionRailBlock;
import dev.travelboy.travelersrailways.block.RailSigns;
import dev.travelboy.travelersrailways.block.SignalRailBlock;
import dev.travelboy.travelersrailways.block.StationRailBlock;
import dev.travelboy.travelersrailways.init.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Station Sign, Signal and Junction Sign: used on a plain vanilla rail, they turn it into a vanilla-looking
 * station, signal or junction rail with the sign standing on the edge nearest to where you clicked.
 */
public class RailSignItem extends Item {
    public enum Kind { STATION, SIGNAL, JUNCTION }

    private final Kind kind;
    private final dev.travelboy.travelersrailways.block.SignalType signalType;

    public RailSignItem(Properties props, Kind kind) {
        this(props, kind, dev.travelboy.travelersrailways.block.SignalType.BLOCK);
    }

    public RailSignItem(Properties props, Kind kind, dev.travelboy.travelersrailways.block.SignalType signalType) {
        super(props);
        this.kind = kind;
        this.signalType = signalType;
    }

    public dev.travelboy.travelersrailways.block.SignalType signalType() {
        return signalType;
    }

    /** The wood a sign item is made of. */
    public static dev.travelboy.travelersrailways.block.SignWood wood(ItemStack stack) {
        var tag = stack.getTag();
        var w = tag == null ? null : dev.travelboy.travelersrailways.block.SignWood.byName(tag.getString("Wood"));
        return w == null ? dev.travelboy.travelersrailways.block.SignWood.DEFAULT : w;
    }

    /** The same stack made of the given wood (the default wood is stored as no tag, so old and new stacks merge). */
    public static ItemStack withWood(ItemStack stack, dev.travelboy.travelersrailways.block.SignWood wood) {
        if (wood == null || wood == dev.travelboy.travelersrailways.block.SignWood.DEFAULT) {
            if (stack.getTag() != null) {
                stack.getTag().remove("Wood");
                if (stack.getTag().isEmpty()) stack.setTag(null);
            }
        } else {
            stack.getOrCreateTag().putString("Wood", wood.getSerializedName());
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.travelersrailways.wooden_sign", Component.translatable(wood(stack).translationKey()), super.getName(stack));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = ctx.getPlayer();
        Vec3 hit = ctx.getClickLocation();

        // On an existing signal: the same block-family type makes it two-way; another type replaces it.
        if (kind == Kind.SIGNAL && state.getBlock() instanceof SignalRailBlock) {
            var current = state.getValue(SignalRailBlock.TYPE);
            if (current == signalType) {
                if (signalType.isPath()) return fail(player, "travelersrailways.message.path_one_way");
                if (state.getValue(SignalRailBlock.BOTH)) return fail(player, "travelersrailways.message.signal_full");
                if (!level.isClientSide) {
                    level.setBlock(pos, state.setValue(SignalRailBlock.BOTH, true), Block.UPDATE_ALL);
                    used(level, pos, ctx.getItemInHand(), player);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                int old = state.getValue(SignalRailBlock.BOTH) ? 2 : 1;
                if (player == null || !player.getAbilities().instabuild) {
                    Block.popResource(level, pos, RailSigns.signItem(state, SignalRailBlock.itemFor(current), old));
                }
                level.setBlock(pos, state.setValue(SignalRailBlock.TYPE, signalType).setValue(SignalRailBlock.BOTH, false)
                    .setValue(RailSigns.WOOD, wood(ctx.getItemInHand())), Block.UPDATE_ALL);
                used(level, pos, ctx.getItemInHand(), player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // a Junction Sign on a curve's rail end block where the track splits (a switch): the sign stands on the side
        // away from the branch, its plate showing the way the switch is set
        if (kind == Kind.JUNCTION && state.getBlock() instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlock
            && !state.getValue(dev.travelboy.travelersrailways.block.TrackAnchorBlock.DIAGONAL)
            && level.getBlockEntity(pos) instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity be) {
            return signSwitch(ctx, level, pos, be, player);
        }
        // a Junction Sign where a branch leaves a curve (a wye): the joint block there has nothing to click, so a click
        // on the ground under it, or right beside it, means the joint
        if (kind == Kind.JUNCTION && !state.is(net.minecraft.tags.BlockTags.RAILS)) {
            BlockPos joint = switchJointNear(level, pos.relative(ctx.getClickedFace()), hit);
            if (joint != null && level.getBlockEntity(joint) instanceof dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity be)
                return signSwitch(ctx, level, joint, be, player);
        }
        if (!state.is(Blocks.RAIL)) return InteractionResult.PASS;
        RailShape shape = state.getValue(RailBlock.SHAPE);
        if (shape.isAscending()) return fail(player, "travelersrailways.message.flat_rail");
        boolean straight = shape == RailShape.NORTH_SOUTH || shape == RailShape.EAST_WEST;
        if (kind != Kind.JUNCTION && !straight) return fail(player, "travelersrailways.message.straight_rail");

        Direction side = RailSigns.edgeFor(shape, pos, hit);
        var wood = wood(ctx.getItemInHand());
        BlockState result = switch (kind) {
            case STATION -> ModBlocks.STATION_RAIL.get().defaultBlockState()
                .setValue(StationRailBlock.SHAPE, shape).setValue(StationRailBlock.SIGN, side);
            case SIGNAL -> {
                Direction facing = lookAlong(player, shape);
                yield ModBlocks.SIGNAL_RAIL.get().defaultBlockState()
                    .setValue(SignalRailBlock.FACING, facing).setValue(SignalRailBlock.SHAPE, shape).setValue(SignalRailBlock.SIGN, side)
                    .setValue(SignalRailBlock.TYPE, signalType);
            }
            case JUNCTION -> ModBlocks.JUNCTION_RAIL.get().defaultBlockState()
                .setValue(JunctionRailBlock.SHAPE, shape).setValue(JunctionRailBlock.SIGN, side);
        };
        result = result.setValue(RailSigns.WOOD, wood);
        if (state.hasProperty(RailBlock.WATERLOGGED)) result = result.setValue(RailBlock.WATERLOGGED, state.getValue(RailBlock.WATERLOGGED));
        if (!level.isClientSide) {
            level.setBlock(pos, result, Block.UPDATE_ALL);
            used(level, pos, ctx.getItemInHand(), player);
            if (kind == Kind.JUNCTION && player != null) {
                // say how many ways lead out, so a junction that can't work is noticed at once
                int ways = dev.travelboy.travelersrailways.rail.RailGeometry.connectedSides(level, pos).size();
                player.displayClientMessage(ways >= 3 ? Component.translatable("travelersrailways.message.junction_ways", ways)
                    : Component.translatable("travelersrailways.message.junction_few", ways), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The direction along the track the player is looking (a signal guards trains travelling that way). */
    static Direction lookAlong(Player player, RailShape shape) {
        if (player == null) return shape == RailShape.EAST_WEST ? Direction.EAST : Direction.NORTH;
        Vec3 look = player.getLookAngle();
        if (shape == RailShape.EAST_WEST) return look.x >= 0 ? Direction.EAST : Direction.WEST;
        return look.z >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** A Junction Sign on a switch (a curve's rail end block, or a joint where a branch leaves a curve). */
    private InteractionResult signSwitch(UseOnContext ctx, Level level, BlockPos pos, dev.travelboy.travelersrailways.block.TrackAnchorBlockEntity be, Player player) {
        var sw = dev.travelboy.travelersrailways.rail.Switches.layout(level, pos);
        if (sw == null) return fail(player, "travelersrailways.message.not_a_switch");
        if (be.signSide() != null) return fail(player, "travelersrailways.message.switch_has_sign");
        Direction branch = null;
        for (var w : sw.ways()) if (w.label() != sw.trunk() && w.label() != sw.straight()) branch = w.label();
        Direction side = branch != null ? branch.getOpposite() : sw.trunk().getClockWise();
        if (!level.isClientSide) {
            be.setSign(side, wood(ctx.getItemInHand()));
            be.setSignRoute(dev.travelboy.travelersrailways.rail.RailGeometry.shapeBetween(sw.trunk(), sw.straight()));
            used(level, pos, ctx.getItemInHand(), player);
            if (player != null) player.displayClientMessage(Component.translatable("travelersrailways.message.switch_sign"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * The joint block of a switch (where a branch leaves a curve) at {@code at} or right beside it, the nearest to
     * where the click landed; null if there is none. Joints have no shape, so clicks land on the ground under them.
     */
    @org.jetbrains.annotations.Nullable
    public static BlockPos switchJointNear(Level level, BlockPos at, Vec3 hit) {
        BlockPos best = null;
        double bestD = 1.6 * 1.6;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos p = at.offset(dx, 0, dz);
            if (!(level.getBlockState(p).getBlock() instanceof dev.travelboy.travelersrailways.block.TrackJointBlock)) continue;
            double ddx = p.getX() + 0.5 - hit.x, ddz = p.getZ() + 0.5 - hit.z, d = ddx * ddx + ddz * ddz;
            if (d < bestD && dev.travelboy.travelersrailways.rail.Switches.layout(level, p) != null) { best = p; bestD = d; }
        }
        return best;
    }

    private static void used(Level level, BlockPos pos, ItemStack stack, Player player) {
        if (stack.getItem() instanceof RailSignItem item && player != null) {
            String event = switch (item.kind) {
                case STATION -> "station_built";
                case JUNCTION -> "junction_built";
                case SIGNAL -> item.signalType.isPath() ? "path_signal_built"
                    : item.signalType == dev.travelboy.travelersrailways.block.SignalType.BLOCK ? "signal_built" : "presignal_built";
            };
            dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, event);
        }
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 1f);
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
    }

    private static InteractionResult fail(Player player, String key) {
        if (player != null) player.displayClientMessage(Component.translatable(key), true);
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String key = kind == Kind.SIGNAL ? "item.travelersrailways.signal." + signalType.getSerializedName() + ".hint"
            : "item.travelersrailways." + kind.name().toLowerCase(java.util.Locale.ROOT) + "_sign.hint";
        List<Component> details = new java.util.ArrayList<>();
        details.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        if (kind == Kind.SIGNAL) details.add(Component.translatable("item.travelersrailways.signal.place_hint").withStyle(ChatFormatting.DARK_GRAY));
        Details.add(tooltip, details);
    }
}
