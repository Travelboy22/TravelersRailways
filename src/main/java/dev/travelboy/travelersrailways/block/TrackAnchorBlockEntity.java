package dev.travelboy.travelersrailways.block;

import dev.travelboy.travelersrailways.curve.Connection;
import dev.travelboy.travelersrailways.curve.CurveGeometry;
import dev.travelboy.travelersrailways.curve.EndDir;
import dev.travelboy.travelersrailways.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the curve pieces that start or end at this block: one per way along the track, or, where the track splits
 * (a switch: see {@link dev.travelboy.travelersrailways.rail.Switches}), two ways out on one side and one on the other.
 * A plain rail beside an end block counts as a way too.
 */
public class TrackAnchorBlockEntity extends BlockEntity {
    public static final int MAX_CONNECTIONS = 3;

    /** A Junction Sign standing on this end block (where the track splits): the edge it stands on, or null. */
    @Nullable private net.minecraft.core.Direction signSide;
    private SignWood signWood = SignWood.DEFAULT;
    /** The way the switch was last set, as the shape drawn on the sign's plate (seen from the sign). */
    private net.minecraft.world.level.block.state.properties.RailShape signRoute = net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH;

    private final List<Connection> connections = new ArrayList<>();
    /** Set when a creative player breaks the block: the pieces then drop no rails. */
    public boolean noDrops;
    /** The kind of rail this end block replaced (what it turns back into, and what it drops). */
    private net.minecraft.resources.ResourceLocation baseType = dev.travelboy.travelersrailways.api.RailTypes.RAIL.id;
    private List<CurveGeometry> clientGeometry;

    public TrackAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRACK_ANCHOR.get(), pos, state);
    }

    /**
     * Joints and cut ends made before 1.6.14 were rail end blocks drawn as nothing. Minecarts took them for rails
     * (and were drawn snapped to them, half off the curve): turn them into joint blocks, keeping their pieces.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        BlockState s = getBlockState();
        if (!(s.getBlock() instanceof TrackAnchorBlock) || !s.getValue(TrackAnchorBlock.DIAGONAL)) return;
        BlockPos pos = worldPosition;
        server.getServer().execute(() -> {
            if (!(server.getBlockEntity(pos) instanceof TrackAnchorBlockEntity old) || !(old.getBlockState().getBlock() instanceof TrackAnchorBlock)
                || !old.getBlockState().getValue(TrackAnchorBlock.DIAGONAL)) return;
            CompoundTag data = old.saveWithoutMetadata();
            boolean water = old.getBlockState().getValue(TrackAnchorBlock.WATERLOGGED);
            server.setBlock(pos, dev.travelboy.travelersrailways.init.ModBlocks.TRACK_JOINT.get().defaultBlockState()
                .setValue(TrackJointBlock.WATERLOGGED, water), Block.UPDATE_ALL);
            if (server.getBlockEntity(pos) instanceof TrackAnchorBlockEntity joint) {
                joint.load(data);
                joint.changed();
            }
        });
    }

    public dev.travelboy.travelersrailways.api.RailType baseType() {
        return dev.travelboy.travelersrailways.api.RailTypes.getOrRail(baseType);
    }

    public void setBaseType(dev.travelboy.travelersrailways.api.RailType type) {
        baseType = type.id;
        changed();
    }

    /** Every piece at this end, broken ones included. */
    public List<Connection> connections() {
        return List.copyOf(connections);
    }

    /**
     * The piece leaving this block in {@code dir} that carts can run along, or null. A piece with a broken-out
     * section is left out here: riding, the look-ahead and routing all treat it as the end of the line.
     */
    @Nullable
    public Connection connection(EndDir dir) {
        Connection c = anyConnection(dir);
        return c != null && c.intact() ? c : null;
    }

    /** The piece leaving this block in {@code dir}, broken or not. */
    @Nullable
    public Connection anyConnection(EndDir dir) {
        for (Connection c : connections) if (c.mine() == dir) return c;
        return null;
    }

    /** The piece to {@code other}, broken or not. */
    @Nullable
    public Connection connectionTo(BlockPos other) {
        for (Connection c : connections) if (c.other().equals(other)) return c;
        return null;
    }

    /** Replaces the broken-out sections of the piece to {@code other}. */
    public void setGaps(BlockPos other, List<Integer> gaps) {
        for (int i = 0; i < connections.size(); i++) {
            if (connections.get(i).other().equals(other)) connections.set(i, connections.get(i).withGaps(gaps));
        }
        changed();
    }

    /** True if this is the exact end of a piece cut short at a gap (rather than the middle of a block, facing one of 8 ways). */
    public boolean free() {
        for (Connection c : connections) if (c.freeMine()) return true;
        return false;
    }

    /**
     * True if a piece can leave this block in {@code dir}: in line with every other way here (pieces and plain rails
     * beside a rail end block), with at most two ways out on one side (a switch) and one on the other.
     */
    public boolean canAdd(EndDir dir) {
        if (connections.size() >= MAX_CONNECTIONS) return false;
        int same = 0, opposite = 0;
        for (Connection c : connections) {
            if (c.mine() == dir) same++;
            else if (c.mine() == dir.opposite()) opposite++;
            else return false;
        }
        same += plainWays(dir);
        opposite += plainWays(dir.opposite());
        if (same >= 2) return false;
        // a second way out on one side makes a switch: it needs the track it splits from, on the other side
        return same == 0 ? opposite <= 2 : opposite == 1;
    }

    /** 1 if a plain rail beside this rail end block carries on in {@code dir}, else 0. */
    public int plainWays(EndDir dir) {
        net.minecraft.core.Direction side = dir.cardinal();
        if (side == null || level == null) return 0;
        BlockState s = getBlockState();
        if (!(s.getBlock() instanceof TrackAnchorBlock) || s.getValue(TrackAnchorBlock.DIAGONAL)) return 0;
        if (s.getValue(TrackAnchorBlock.SHAPE) != (side.getAxis() == net.minecraft.core.Direction.Axis.X
            ? net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST : net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH)) return 0;
        return dev.travelboy.travelersrailways.rail.RailGeometry.next(level, worldPosition, side, false) != null ? 1 : 0;
    }

    // ------------------------------------------------------------------ junction sign

    @Nullable
    public net.minecraft.core.Direction signSide() {
        return signSide;
    }

    public SignWood signWood() {
        return signWood;
    }

    public net.minecraft.world.level.block.state.properties.RailShape signRoute() {
        return signRoute;
    }

    public void setSign(@Nullable net.minecraft.core.Direction side, SignWood wood) {
        signSide = side;
        signWood = wood;
        changed();
    }

    /** Shows the way the switch is set on the sign's plate (only sent to players when it changes). */
    public void setSignRoute(net.minecraft.world.level.block.state.properties.RailShape route) {
        if (signSide == null || route == signRoute) return;
        signRoute = route;
        changed();
    }

    public void add(Connection c) {
        connections.add(c);
        changed();
    }

    public void removeTo(BlockPos other) {
        connections.removeIf(c -> c.other().equals(other));
        changed();
    }

    private void changed() {
        clientGeometry = null;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Geometry of the pieces this block owns (draws), cached on the client. */
    public List<CurveGeometry> ownedGeometry() {
        if (clientGeometry == null) {
            List<CurveGeometry> list = new ArrayList<>();
            for (Connection c : connections) if (c.ownedBy(worldPosition)) list.add(c.geometry(worldPosition));
            clientGeometry = list;
        }
        return clientGeometry;
    }

    public List<Connection> owned() {
        List<Connection> list = new ArrayList<>();
        for (Connection c : connections) if (c.ownedBy(worldPosition)) list.add(c);
        return list;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (Connection c : connections) list.add(c.save());
        tag.put("connections", list);
        tag.putString("base", baseType.toString());
        if (signSide != null) {
            tag.putString("sign", signSide.getSerializedName());
            tag.putString("signWood", signWood.getSerializedName());
            tag.putString("signRoute", signRoute.getSerializedName());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        connections.clear();
        for (Tag t : tag.getList("connections", Tag.TAG_COMPOUND)) connections.add(Connection.load((CompoundTag) t));
        var base = tag.contains("base") ? net.minecraft.resources.ResourceLocation.tryParse(tag.getString("base")) : null;
        baseType = base != null ? base : dev.travelboy.travelersrailways.api.RailTypes.RAIL.id;
        signSide = tag.contains("sign") ? net.minecraft.core.Direction.byName(tag.getString("sign")) : null;
        if (signSide != null && signSide.getAxis().isVertical()) signSide = null;
        signWood = SignWood.DEFAULT;
        for (SignWood w : SignWood.values()) if (w.getSerializedName().equals(tag.getString("signWood"))) signWood = w;
        signRoute = net.minecraft.world.level.block.state.properties.RailShape.NORTH_SOUTH;
        for (var r : net.minecraft.world.level.block.state.properties.RailShape.values()) if (r.getSerializedName().equals(tag.getString("signRoute"))) signRoute = r;
        clientGeometry = null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(worldPosition);
        for (Connection c : owned()) box = box.minmax(new net.minecraft.world.phys.AABB(c.other())).inflate(2);
        return box;
    }
}
