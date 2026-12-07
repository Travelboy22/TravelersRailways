package dev.travelboy.travelersrailways.network;

import dev.travelboy.travelersrailways.TravelersRailways;
import dev.travelboy.travelersrailways.block.StationBlockEntity;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import dev.travelboy.travelersrailways.schedule.Schedule;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server packets: renaming a station, saving a schedule from its editor, and placing or cancelling
 * a curve. The server checks each packet (distance, held item) before it changes anything.
 */
public final class ModNetwork {
    private ModNetwork() {}

    public record RenameStation(BlockPos pos, String name) implements CustomPacketPayload {
        public static final Type<RenameStation> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "rename_station"));
        public static final StreamCodec<ByteBuf, RenameStation> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RenameStation::pos, ByteBufCodecs.stringUtf8(256), RenameStation::name, RenameStation::new);

        @Override public Type<RenameStation> type() { return TYPE; }
    }

    public record SaveSchedule(boolean mainHand, CompoundTag schedule) implements CustomPacketPayload {
        public static final Type<SaveSchedule> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "save_schedule"));
        public static final StreamCodec<FriendlyByteBuf, SaveSchedule> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SaveSchedule::mainHand, ByteBufCodecs.COMPOUND_TAG, SaveSchedule::schedule, SaveSchedule::new);

        @Override public Type<SaveSchedule> type() { return TYPE; }
    }

    /** Second click of curve placement: the target end the client previewed. */
    public record PlaceCurve(BlockPos pos, String dir) implements CustomPacketPayload {
        public static final Type<PlaceCurve> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "place_curve"));
        public static final StreamCodec<ByteBuf, PlaceCurve> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PlaceCurve::pos, ByteBufCodecs.stringUtf8(8), PlaceCurve::dir, PlaceCurve::new);

        @Override public Type<PlaceCurve> type() { return TYPE; }
    }

    /** Left-click in the air while laying a curve: forget the chosen start. */
    public record CancelCurve() implements CustomPacketPayload {
        public static final Type<CancelCurve> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TravelersRailways.MODID, "cancel_curve"));
        public static final StreamCodec<ByteBuf, CancelCurve> CODEC = StreamCodec.unit(new CancelCurve());

        @Override public Type<CancelCurve> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("1");
        reg.playToServer(RenameStation.TYPE, RenameStation.CODEC, ModNetwork::handleRename);
        reg.playToServer(SaveSchedule.TYPE, SaveSchedule.CODEC, ModNetwork::handleSave);
        reg.playToServer(PlaceCurve.TYPE, PlaceCurve.CODEC, ModNetwork::handlePlaceCurve);
        reg.playToServer(CancelCurve.TYPE, CancelCurve.CODEC, (msg, ctx) -> ctx.enqueueWork(() ->
            dev.travelboy.travelersrailways.curve.CurvePlacement.cancel(ctx.player(), ctx.player().getMainHandItem())));
    }

    private static void handleRename(RenameStation msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player player = ctx.player();
            if (player.distanceToSqr(msg.pos().getCenter()) > 64) return;
            if (!player.level().isLoaded(msg.pos()) || !player.mayBuild()) return;
            if (player.level().getBlockEntity(msg.pos()) instanceof StationBlockEntity be) be.setStationName(msg.name());
        });
    }

    private static void handleSave(SaveSchedule msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player player = ctx.player();
            ItemStack stack = player.getItemInHand(msg.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            if (!(stack.getItem() instanceof ScheduleItem)) return;
            ScheduleItem.set(stack, Schedule.load(msg.schedule()));
        });
    }

    private static void handlePlaceCurve(PlaceCurve msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Player player = ctx.player();
            ItemStack stack = player.getMainHandItem();
            if (!dev.travelboy.travelersrailways.curve.CurvePlacement.isRailItem(stack)) return;
            var start = dev.travelboy.travelersrailways.curve.CurvePlacement.selection(stack);
            var dir = dev.travelboy.travelersrailways.curve.EndDir.byName(msg.dir());
            if (start == null || dir == null || !player.level().isLoaded(msg.pos())) return;
            dev.travelboy.travelersrailways.curve.CurvePlacement.finish(player.level(), player, stack, start,
                new dev.travelboy.travelersrailways.curve.CurvePlacement.End(msg.pos(), dir));
        });
    }
}
