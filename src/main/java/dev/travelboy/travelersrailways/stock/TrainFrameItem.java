package dev.travelboy.travelersrailways.stock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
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

import java.util.List;

/** Use on a plain straight rail to put a Train Frame on it. */
public class TrainFrameItem extends Item {
    public TrainFrameItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.RAIL)) return InteractionResult.PASS;
        RailShape shape = state.getValue(RailBlock.SHAPE);
        if (shape != RailShape.NORTH_SOUTH && shape != RailShape.EAST_WEST) {
            if (!level.isClientSide && ctx.getPlayer() != null)
                ctx.getPlayer().displayClientMessage(Component.translatable("travelersrailways.train.frame_straight"), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, StockRegistry.FRAMED_RAIL.get().defaultBlockState().setValue(FramedRailBlock.SHAPE, shape)
                .setValue(FramedRailBlock.WATERLOGGED, state.getValue(RailBlock.WATERLOGGED)), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1f);
            if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level ctx, List<Component> tooltip, TooltipFlag flag) {
        dev.travelboy.travelersrailways.item.Details.add(tooltip, Component.translatable("item.travelersrailways.train_frame.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
