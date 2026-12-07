package dev.travelboy.travelersrailways.compat.kubejs;

import dev.latvian.mods.kubejs.block.BlockBuilder;
import dev.latvian.mods.kubejs.block.BlockRenderType;
import dev.latvian.mods.kubejs.client.ModelGenerator;
import dev.latvian.mods.kubejs.client.VariantBlockStateGenerator;
import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.util.ID;
import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import dev.travelboy.travelersrailways.block.CustomRailBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * KubeJS block type {@code travelersrailways:rail}: a new kind of rail. In a startup script:
 * <pre>
 * StartupEvents.registry('block', event => {
 *   event.create('copper_rail', 'travelersrailways:rail')
 *     .displayName('Copper Rail')
 *     .railTexture('kubejs:block/copper_rail')       // straight rail texture (16x16, like block/rail)
 *     .cornerTexture('kubejs:block/copper_rail_corner')
 *     .maxSpeed(0.25)          // blocks per tick (vanilla rail 0.4)
 *     .curveMinRadius(12)      // curves no tighter than 12 blocks
 *     .curveMaxSlope(0.25)     // curves climb at most 1 block per 4
 *     .curveCost(0.5)          // a curve costs half a rail per block
 * })
 * </pre>
 * Recipes are made as usual in server scripts ({@code event.shaped('16x kubejs:copper_rail', ...)}).
 */
public class RailBlockBuilder extends BlockBuilder {
    public final transient RailType type;
    public transient String railTexture;
    public transient String cornerTexture;

    public RailBlockBuilder(ResourceLocation id) {
        super(id);
        type = new RailType(id, id, id.withPath(ID.BLOCK));
        copyPropertiesFrom(Blocks.RAIL);
        renderType(BlockRenderType.CUTOUT);
        noCollision();
        notSolid();
        hardness(0.7f);
        resistance(0.7f);
        soundType(net.minecraft.world.level.block.SoundType.METAL);
        tagBoth(new ResourceLocation[]{BlockTags.RAILS.location()});
    }

    // ------------------------------------------------------------------ look

    /** Texture of the straight rail (and of curve pieces). Default: {@code <namespace>:block/<name>}. */
    public RailBlockBuilder railTexture(String texture) {
        railTexture = texture;
        type.texture = ResourceLocation.parse(texture);
        return this;
    }

    /** Texture of the 90 degree corner rail. Default: the straight texture with {@code _corner} added. */
    public RailBlockBuilder cornerTexture(String texture) {
        cornerTexture = texture;
        return this;
    }

    /** Texture drawn on curve pieces, if it should differ from the straight rail texture. */
    public RailBlockBuilder curveTexture(String texture) {
        type.texture = ResourceLocation.parse(texture);
        return this;
    }

    // ------------------------------------------------------------------ behaviour (see RailType)

    public RailBlockBuilder maxSpeed(double v) { type.maxSpeed = v; return this; }
    public RailBlockBuilder acceleration(double v) { type.acceleration = v; return this; }
    public RailBlockBuilder friction(double v) { type.friction = v; return this; }
    public RailBlockBuilder curves(boolean v) { type.curves = v; return this; }
    public RailBlockBuilder corners(boolean v) { type.corners = v; return this; }
    public RailBlockBuilder slopes(boolean v) { type.slopes = v; return this; }
    public RailBlockBuilder curveMinRadius(double v) { type.curveMinRadius = v; return this; }
    public RailBlockBuilder curveMaxSlope(double v) { type.curveMaxSlope = v; return this; }
    public RailBlockBuilder curveMaxLength(int v) { type.curveMaxLength = v; return this; }
    public RailBlockBuilder curveCost(double v) { type.curveCost = v; return this; }

    @Override
    public Block createObject() {
        RailTypes.register(type);
        return new CustomRailBlock(createProperties(), type);
    }

    // ------------------------------------------------------------------ generated assets (like vanilla's rail)

    private String straightTex() {
        return railTexture != null ? railTexture : id.withPath(ID.BLOCK).toString();
    }

    private String cornerTex() {
        return cornerTexture != null ? cornerTexture : straightTex() + "_corner";
    }

    private ResourceLocation model(String suffix) {
        return id.withPath(p -> "block/" + p + suffix);
    }

    @Override
    protected void generateBlockState(VariantBlockStateGenerator bs) {
        bs.variant("shape=north_south", v -> v.model(model("")));
        bs.variant("shape=east_west", v -> v.model(model("")).y(90));
        bs.variant("shape=ascending_east", v -> v.model(model("_raised_ne")).y(90));
        bs.variant("shape=ascending_west", v -> v.model(model("_raised_sw")).y(90));
        bs.variant("shape=ascending_north", v -> v.model(model("_raised_ne")));
        bs.variant("shape=ascending_south", v -> v.model(model("_raised_sw")));
        bs.variant("shape=south_east", v -> v.model(model("_corner")));
        bs.variant("shape=south_west", v -> v.model(model("_corner")).y(90));
        bs.variant("shape=north_west", v -> v.model(model("_corner")).y(180));
        bs.variant("shape=north_east", v -> v.model(model("_corner")).y(270));
    }

    @Override
    protected void generateBlockModels(KubeAssetGenerator gen) {
        String straight = straightTex(), corner = cornerTex();
        gen.blockModel(id, m -> rail(m, "rail_flat", straight));
        gen.blockModel(id.withPath(p -> p + "_corner"), m -> rail(m, "rail_curved", corner));
        gen.blockModel(id.withPath(p -> p + "_raised_ne"), m -> rail(m, "template_rail_raised_ne", straight));
        gen.blockModel(id.withPath(p -> p + "_raised_sw"), m -> rail(m, "template_rail_raised_sw", straight));
    }

    private static void rail(ModelGenerator m, String parent, String texture) {
        m.parent(ResourceLocation.withDefaultNamespace("block/" + parent));
        m.texture("rail", texture);
    }

    @Override
    protected void generateItemModel(ModelGenerator m) {
        m.parent(KubeAssetGenerator.GENERATED_ITEM_MODEL);
        m.texture("layer0", straightTex());
    }
}
