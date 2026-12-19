package dev.travelboy.travelersrailways.network;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import dev.travelboy.travelersrailways.schedule.Schedule;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Client-to-server packets: renaming a station, saving a schedule from its editor, and placing or cancelling
 * a curve. The server checks each packet (distance, held item) before it changes anything.
 */
public final class ModNetwork {
    private ModNetwork() {}

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(TravelersRailways.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record RenameStation(BlockPos pos, String name) {
        static void encode(RenameStation m, FriendlyByteBuf buf) {
            buf.writeBlockPos(m.pos);
            buf.writeUtf(m.name, 256);
        }

        static RenameStation decode(FriendlyByteBuf buf) {
            return new RenameStation(buf.readBlockPos(), buf.readUtf(256));
        }
    }

    public record SaveSchedule(boolean mainHand, CompoundTag schedule) {
        static void encode(SaveSchedule m, FriendlyByteBuf buf) {
            buf.writeBoolean(m.mainHand);
            buf.writeNbt(m.schedule);
        }

        static SaveSchedule decode(FriendlyByteBuf buf) {
            boolean main = buf.readBoolean();
            CompoundTag tag = buf.readNbt();
            return new SaveSchedule(main, tag == null ? new CompoundTag() : tag);
        }
    }

    /** Second click of curve placement: the target end the client previewed. */
    public record PlaceCurve(BlockPos pos, String dir) {
        static void encode(PlaceCurve m, FriendlyByteBuf buf) {
            buf.writeBlockPos(m.pos);
            buf.writeUtf(m.dir, 8);
        }

        static PlaceCurve decode(FriendlyByteBuf buf) {
            return new PlaceCurve(buf.readBlockPos(), buf.readUtf(8));
        }
    }

    /** Left-click in the air while laying a curve: forget the chosen start. */
    public record CancelCurve() {
        static void encode(CancelCurve m, FriendlyByteBuf buf) {
        }

        static CancelCurve decode(FriendlyByteBuf buf) {
            return new CancelCurve();
        }
    }

    /** Left-click on a curve piece (break that section) or right-click on a gap with a rail (mend it). */
    /** A click on a curve section: {@link #BREAK} it, {@link #MEND} a gap, {@link #SPLIT_OWNER_SIDE split} the piece at a gap (starting a new piece from that side), or {@link #BREAK_PIECE}. */
    public record CurveSection(BlockPos owner, BlockPos other, int section, int action) {
        public static final int BREAK = 0, MEND = 1, SPLIT_OWNER_SIDE = 2, BREAK_PIECE = 3, SPLIT_OTHER_SIDE = 4, START_OWNER_END = 5, START_OTHER_END = 6, JOIN = 7, PLACE_VEHICLE = 8, BRANCH = 9;

        static void encode(CurveSection m, FriendlyByteBuf buf) {
            buf.writeBlockPos(m.owner);
            buf.writeBlockPos(m.other);
            buf.writeVarInt(m.section);
            buf.writeVarInt(m.action);
        }

        static CurveSection decode(FriendlyByteBuf buf) {
            return new CurveSection(buf.readBlockPos(), buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, RenameStation.class, RenameStation::encode, RenameStation::decode, ModNetwork::handleRename,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SaveSchedule.class, SaveSchedule::encode, SaveSchedule::decode, ModNetwork::handleSave,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, PlaceCurve.class, PlaceCurve::encode, PlaceCurve::decode, ModNetwork::handlePlaceCurve,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, CancelCurve.class, CancelCurve::encode, CancelCurve::decode, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer player = ctx.get().getSender();
                if (player != null) dev.travelboy.travelersrailways.curve.CurvePlacement.cancel(player, player.getMainHandItem());
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(4, CurveSection.class, CurveSection::encode, CurveSection::decode, ModNetwork::handleCurveSection,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static void handleCurveSection(CurveSection msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            var level = player.serverLevel();
            if (!player.mayBuild() || !level.isLoaded(msg.owner()) || !level.isLoaded(msg.other())) return;
            if (msg.action() == CurveSection.JOIN) { // two cut ends, not a piece
                var at = net.minecraft.world.phys.Vec3.atCenterOf(msg.owner()).add(net.minecraft.world.phys.Vec3.atCenterOf(msg.other())).scale(0.5);
                if (player.getEyePosition().distanceTo(at) <= player.getBlockReach() + 8)
                    dev.travelboy.travelersrailways.curve.Curves.joinEnds(level, msg.owner(), msg.other(), player);
                return;
            }
            var mid = dev.travelboy.travelersrailways.curve.CurveSections.middle(level, msg.owner(), msg.other(), msg.section());
            if (mid == null || player.getEyePosition().distanceTo(mid) > player.getBlockReach() + 2) return;
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            switch (msg.action()) {
                case CurveSection.MEND -> dev.travelboy.travelersrailways.curve.Curves.mendSection(level, msg.owner(), msg.other(), msg.section(), player, hand);
                case CurveSection.SPLIT_OWNER_SIDE, CurveSection.SPLIT_OTHER_SIDE -> dev.travelboy.travelersrailways.curve.Curves.splitAt(level, msg.owner(), msg.other(), msg.section(), player,
                    hand, msg.action() == CurveSection.SPLIT_OWNER_SIDE);
                case CurveSection.START_OWNER_END -> dev.travelboy.travelersrailways.curve.Curves.startFromEnd(level, msg.owner(), player, InteractionHand.MAIN_HAND);
                case CurveSection.START_OTHER_END -> dev.travelboy.travelersrailways.curve.Curves.startFromEnd(level, msg.other(), player, InteractionHand.MAIN_HAND);
                case CurveSection.PLACE_VEHICLE -> dev.travelboy.travelersrailways.curve.CurveVehicles.place(level, msg.owner(), msg.other(), msg.section(), player, InteractionHand.MAIN_HAND);
                case CurveSection.BREAK_PIECE -> dev.travelboy.travelersrailways.curve.Curves.breakAttached(level, msg.owner(), msg.other(), player);
                case CurveSection.BRANCH -> dev.travelboy.travelersrailways.curve.Curves.branchAt(level, msg.owner(), msg.other(), msg.section(), player, InteractionHand.MAIN_HAND);
                default -> dev.travelboy.travelersrailways.curve.Curves.breakSection(level, msg.owner(), msg.other(), msg.section(), player);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handlePlaceCurve(PlaceCurve msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (!dev.travelboy.travelersrailways.curve.CurvePlacement.isRailItem(stack)) return;
            var start = dev.travelboy.travelersrailways.curve.CurvePlacement.selection(stack);
            var dir = dev.travelboy.travelersrailways.curve.EndDir.byName(msg.dir());
            if (start == null || dir == null || !player.level().isLoaded(msg.pos())) return;
            dev.travelboy.travelersrailways.curve.CurvePlacement.finish(player.level(), player, stack, start,
                new dev.travelboy.travelersrailways.curve.CurvePlacement.End(msg.pos(), dir));
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleRename(RenameStation msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (player.distanceToSqr(msg.pos().getCenter()) > 64) return;
            if (!player.level().isLoaded(msg.pos()) || !player.mayBuild()) return;
            if (player.level().getBlockEntity(msg.pos()) instanceof StationBlockEntity be) be.setStationName(msg.name());
        });
        ctx.get().setPacketHandled(true);
    }

    private static void handleSave(SaveSchedule msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getItemInHand(msg.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            if (!(stack.getItem() instanceof ScheduleItem)) return;
            ScheduleItem.set(stack, Schedule.load(msg.schedule()));
        });
        ctx.get().setPacketHandled(true);
    }
}
