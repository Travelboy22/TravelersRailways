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

/** Holds the curve pieces that start or end at this block (at most two, one per way along the track). */
public class TrackAnchorBlockEntity extends BlockEntity {
    public static final int MAX_CONNECTIONS = 2;

    private final List<Connection> connections = new ArrayList<>();
    /** Set when a creative player breaks the block: the pieces then drop no rails. */
    public boolean noDrops;
    /** The kind of rail this end block replaced (what it turns back into, and what it drops). */
    private net.minecraft.resources.ResourceLocation baseType = dev.travelboy.travelersrailways.api.RailTypes.RAIL.id;
    private List<CurveGeometry> clientGeometry;

    public TrackAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRACK_ANCHOR.get(), pos, state);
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

    // ------------------------------------------------------------------ loaded end blocks (for picking sections)

    private static final java.util.Map<net.minecraft.world.level.Level, java.util.Set<TrackAnchorBlockEntity>> LOADED = new java.util.WeakHashMap<>();

    /** End blocks currently loaded in this level (client or server). */
    public static synchronized List<TrackAnchorBlockEntity> loaded(net.minecraft.world.level.Level level) {
        var set = LOADED.get(level);
        return set == null ? List.of() : new ArrayList<>(set);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) synchronized (TrackAnchorBlockEntity.class) {
            LOADED.computeIfAbsent(level, l -> java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>())).add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) synchronized (TrackAnchorBlockEntity.class) {
            var set = LOADED.get(level);
            if (set != null) set.remove(this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) synchronized (TrackAnchorBlockEntity.class) {
            var set = LOADED.get(level);
            if (set != null) set.remove(this);
        }
    }

    /** True if a piece can leave this block in {@code dir}: that way is free and in line with any other piece here. */
    public boolean canAdd(EndDir dir) {
        if (connections.size() >= MAX_CONNECTIONS) return false;
        for (Connection c : connections) if (c.mine() == dir || c.mine() != dir.opposite()) return false;
        return true;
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
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        connections.clear();
        for (Tag t : tag.getList("connections", Tag.TAG_COMPOUND)) connections.add(Connection.load((CompoundTag) t));
        var base = tag.contains("base") ? net.minecraft.resources.ResourceLocation.tryParse(tag.getString("base")) : null;
        baseType = base != null ? base : dev.travelboy.travelersrailways.api.RailTypes.RAIL.id;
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
