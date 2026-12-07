package dev.travelboy.travelersrailways.api;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * A kind of rail: how carts move on it and how it may be bent into curves and slopes. Vanilla's rail and powered rail
 * are built in; mods and KubeJS add more (KubeJS: the {@code travelersrailways:rail} block type in a startup script).
 * <p>
 * Every number can be changed later from Java or a KubeJS server script ({@code TravelersRailways.railType(id)});
 * server scripts' changes are undone on {@code /reload} before the scripts run again. Unset curve limits (null) use
 * the global settings in {@code travelersrailways-common.toml}.
 */
public final class RailType {
    public final ResourceLocation id;
    /** Block id of the rail block (often the same as {@link #id}). */
    public final ResourceLocation blockId;
    /** Item used to place it and to lay curves with it (defaults to the block's item). */
    @Nullable public ResourceLocation itemId;
    /** Texture drawn on curve pieces (a block-atlas sprite, e.g. {@code kubejs:block/copper_rail}). */
    public ResourceLocation texture;

    /** Top speed in blocks per tick (vanilla rail: 0.4). Locomotives are capped to it too. */
    public double maxSpeed = 0.4;
    /** Speed added every tick in the direction of travel (powered-rail-like; 0 = none). */
    public double acceleration = 0;
    /** Extra slowdown: speed is multiplied by this every tick (1 = none, 0.95 = sticky). */
    public double friction = 1;
    /** May be bent into curve pieces (Create-style placement and the curve command). */
    public boolean curves = true;
    /** Plain rails of this kind may form corners (vanilla-style 90 degree turns). */
    public boolean corners = true;
    /** Plain rails of this kind may go up and down blocks (vanilla-style slopes). */
    public boolean slopes = true;
    /** Smallest horizontal radius of a curve piece, in blocks (null = global setting). */
    @Nullable public Double curveMinRadius;
    /** Steepest gradient of a curve piece, height per horizontal block (null = global; 0 = no slopes). */
    @Nullable public Double curveMaxSlope;
    /** Longest curve piece, in blocks (null = global setting). */
    @Nullable public Integer curveMaxLength;
    /** Rails a curve piece costs per block of length (1 = one rail per block). */
    public double curveCost = 1;

    private RailType defaults;

    public RailType(ResourceLocation id, ResourceLocation blockId, ResourceLocation texture) {
        this.id = id;
        this.blockId = blockId;
        this.texture = texture;
    }

    public static RailType of(String id) {
        ResourceLocation rl = ResourceLocation.parse(id);
        return new RailType(rl, rl, ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), "block/" + rl.getPath()));
    }

    // ------------------------------------------------------------------ effective values

    public double minRadius() {
        return curveMinRadius != null ? curveMinRadius : RailSettings.curveMinRadius();
    }

    public double maxSlope() {
        return curveMaxSlope != null ? curveMaxSlope : RailSettings.curveMaxSlope();
    }

    public int maxLength() {
        return curveMaxLength != null ? curveMaxLength : RailSettings.curveMaxLength();
    }

    public Block block() {
        return BuiltInRegistries.BLOCK.get(blockId);
    }

    public Item item() {
        if (itemId != null) return BuiltInRegistries.ITEM.get(itemId);
        Item i = block().asItem();
        return i == Items.AIR ? Items.RAIL : i;
    }

    /** True for vanilla's own rail (its end blocks keep the normal rail model). */
    public boolean isVanillaRail() {
        return blockId.equals(BuiltInRegistries.BLOCK.getKey(Blocks.RAIL));
    }

    // ------------------------------------------------------------------ chainable setters (KubeJS, Java)

    public RailType maxSpeed(double v) { maxSpeed = v; return this; }
    public RailType acceleration(double v) { acceleration = v; return this; }
    public RailType friction(double v) { friction = v; return this; }
    public RailType curves(boolean v) { curves = v; return this; }
    public RailType corners(boolean v) { corners = v; return this; }
    public RailType slopes(boolean v) { slopes = v; return this; }
    public RailType curveMinRadius(@Nullable Double v) { curveMinRadius = v; return this; }
    public RailType curveMaxSlope(@Nullable Double v) { curveMaxSlope = v; return this; }
    public RailType curveMaxLength(@Nullable Integer v) { curveMaxLength = v; return this; }
    public RailType curveCost(double v) { curveCost = v; return this; }
    public RailType texture(String v) { texture = ResourceLocation.parse(v); return this; }
    public RailType item(String v) { itemId = ResourceLocation.parse(v); return this; }

    // ------------------------------------------------------------------ defaults (for /reload)

    /** Remembers the current values as this type's defaults (done when it is registered). */
    void freezeDefaults() {
        defaults = copy();
    }

    /** Puts back the values it was registered with. */
    void restoreDefaults() {
        if (defaults == null) return;
        RailType d = defaults;
        itemId = d.itemId; texture = d.texture; maxSpeed = d.maxSpeed; acceleration = d.acceleration; friction = d.friction;
        curves = d.curves; corners = d.corners; slopes = d.slopes; curveMinRadius = d.curveMinRadius; curveMaxSlope = d.curveMaxSlope;
        curveMaxLength = d.curveMaxLength; curveCost = d.curveCost;
    }

    private RailType copy() {
        RailType c = new RailType(id, blockId, texture);
        c.itemId = itemId; c.maxSpeed = maxSpeed; c.acceleration = acceleration; c.friction = friction; c.curves = curves;
        c.corners = corners; c.slopes = slopes; c.curveMinRadius = curveMinRadius; c.curveMaxSlope = curveMaxSlope;
        c.curveMaxLength = curveMaxLength; c.curveCost = curveCost;
        return c;
    }

    @Override
    public String toString() {
        return "RailType[" + id + "]";
    }
}
