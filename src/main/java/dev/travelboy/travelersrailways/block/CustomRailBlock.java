package dev.travelboy.travelersrailways.block;

import com.mojang.serialization.MapCodec;
import dev.travelboy.travelersrailways.api.RailType;
import dev.travelboy.travelersrailways.api.RailTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * A rail block whose behaviour comes from a {@link RailType}: top speed, push, friction, whether it may turn
 * corners or climb blocks. Made by the KubeJS {@code travelersrailways:rail} block type, or by other mods directly.
 */
public class CustomRailBlock extends RailBlock {
    private final RailType type;
    private final MapCodec<RailBlock> codec;

    public CustomRailBlock(Properties props, RailType type) {
        super(props);
        this.type = type;
        this.codec = simpleCodec(p -> new CustomRailBlock(p, type));
    }

    public RailType railType() {
        RailType live = RailTypes.get(type.id);
        return live != null ? live : type;
    }

    @Override
    public MapCodec<RailBlock> codec() {
        return codec;
    }

    @Override
    public boolean isFlexibleRail(BlockState state, BlockGetter level, BlockPos pos) {
        return railType().corners;
    }

    @Override
    public boolean isValidRailShape(RailShape shape) {
        if (!railType().corners && !shape.isAscending() && shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST) return false;
        return railType().slopes || !shape.isAscending();
    }

    @Override
    public boolean canMakeSlopes(BlockState state, BlockGetter level, BlockPos pos) {
        return railType().slopes;
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        return (float) railType().maxSpeed;
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        super.onMinecartPass(state, level, pos, cart);
        if (level.isClientSide) return;
        RailType t = railType();
        Vec3 v = cart.getDeltaMovement();
        double speed = v.horizontalDistance();
        if (t.acceleration != 0 && speed > 0.01) {
            double s2 = Math.max(0, speed + t.acceleration);
            v = new Vec3(v.x / speed * s2, v.y, v.z / speed * s2);
        }
        if (t.friction != 1) v = new Vec3(v.x * t.friction, v.y, v.z * t.friction);
        if (v != cart.getDeltaMovement()) cart.setDeltaMovement(v);
    }
}
