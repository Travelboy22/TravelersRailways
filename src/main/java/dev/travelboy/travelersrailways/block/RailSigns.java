package dev.travelboy.travelersrailways.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shared bits of the sign rails: a vanilla-looking rail with a small sign standing on one edge of the block.
 * {@link #SIGN} is the edge the sign stands on.
 */
public final class RailSigns {
    private RailSigns() {}

    public static final DirectionProperty SIGN = DirectionProperty.create("sign", Direction.Plane.HORIZONTAL);
    /** The wood the sign is made of (its post and board). */
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<SignWood> WOOD =
        net.minecraft.world.level.block.state.properties.EnumProperty.create("wood", SignWood.class);

    /** The sign item a sign rail gives back: the given item made of the rail's wood. */
    public static ItemStack signItem(BlockState state, net.minecraft.world.level.ItemLike item, int count) {
        ItemStack stack = new ItemStack(item, count);
        return dev.travelboy.travelersrailways.item.RailSignItem.withWood(stack, state.getValue(WOOD));
    }

    /** Edge of the block nearest to where it was clicked; for straight rails only the two sides beside the track. */
    public static Direction edgeFor(RailShape shape, BlockPos pos, Vec3 hit) {
        double dx = hit.x - (pos.getX() + 0.5);
        double dz = hit.z - (pos.getZ() + 0.5);
        if (shape == RailShape.NORTH_SOUTH) return dx < 0 ? Direction.WEST : Direction.EAST;
        if (shape == RailShape.EAST_WEST) return dz < 0 ? Direction.NORTH : Direction.SOUTH;
        if (Math.abs(dx) > Math.abs(dz)) return dx < 0 ? Direction.WEST : Direction.EAST;
        return dz < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /** Takes the sign off: the block becomes a plain vanilla rail of the same shape, and the sign item drops. */
    public static void removeSign(Level level, BlockPos pos, RailShape shape, ItemStack sign, @Nullable Player player) {
        BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
        level.setBlock(pos, rail, Block.UPDATE_ALL);
        if (player == null || !player.getAbilities().instabuild) Block.popResource(level, pos, sign);
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    public static Direction rotate(Direction d, net.minecraft.world.level.block.Rotation rot) {
        return rot.rotate(d);
    }
}
