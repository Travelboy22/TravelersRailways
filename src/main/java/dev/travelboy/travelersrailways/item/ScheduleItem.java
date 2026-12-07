package dev.travelboy.travelersrailways.item;

import dev.travelboy.travelersrailways.init.ModDataComponents;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.TrainState;
import dev.travelboy.travelersrailways.schedule.WaitCondition;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * Right-click in the air to edit. Right-click a cart or locomotive to give its train this schedule;
 * sneak + right-click to copy the train's schedule onto the item.
 */
public class ScheduleItem extends Item {
    public ScheduleItem(Properties props) {
        super(props);
    }

    public static Schedule get(ItemStack stack) {
        CompoundTag tag = stack.get(ModDataComponents.SCHEDULE.get());
        return tag == null ? Schedule.EMPTY : Schedule.load(tag);
    }

    public static void set(ItemStack stack, Schedule schedule) {
        if (schedule.isEmpty() && schedule.loop()) stack.remove(ModDataComponents.SCHEDULE.get());
        else stack.set(ModDataComponents.SCHEDULE.get(), schedule.save());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) dev.travelboy.travelersrailways.client.ClientHooks.openScheduleScreen(hand, get(stack));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        Schedule s = get(stack);
        if (s.isEmpty()) {
            tooltip.add(Component.translatable("item.travelersrailways.schedule.empty").withStyle(ChatFormatting.GRAY));
        } else {
            int i = 1;
            for (ScheduleEntry e : s.entries()) {
                MutableComponent line = Component.literal(i++ + ". ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(e.station().isEmpty() ? "?" : e.station()).withStyle(ChatFormatting.GOLD));
                tooltip.add(line);
                for (WaitCondition c : e.conditions()) {
                    tooltip.add(Component.literal("   ").append(c.describe()).withStyle(ChatFormatting.GRAY));
                }
            }
            if (!s.loop()) tooltip.add(Component.translatable("travelersrailways.schedule.no_loop").withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("item.travelersrailways.schedule.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    /** Applying to / copying from carts. Runs before the cart's own interaction (riding, opening GUIs). */
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ScheduleItem) || !(event.getTarget() instanceof AbstractMinecart cart)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getLevel().isClientSide) return;
        Player player = event.getEntity();
        List<AbstractMinecart> cars = Trains.cars(cart);
        if (player.isShiftKeyDown()) {
            AbstractMinecart carrier = Trains.carrier(cars);
            TrainState state = carrier == null ? null : TrainState.get(carrier);
            if (state == null) {
                player.displayClientMessage(Component.translatable("travelersrailways.message.no_schedule"), true);
                return;
            }
            set(stack, state.schedule());
            player.displayClientMessage(Component.translatable("travelersrailways.message.copied", state.schedule().entries().size()), true);
            return;
        }
        Schedule schedule = get(stack);
        for (AbstractMinecart c : cars) TrainState.apply(c, null);
        if (schedule.isEmpty()) {
            player.displayClientMessage(Component.translatable("travelersrailways.message.removed"), true);
            return;
        }
        TrainState.apply(cart, schedule);
        dev.travelboy.travelersrailways.book.RailwayTrigger.fire(player, "schedule_applied");
        player.displayClientMessage(Component.translatable("travelersrailways.message.applied", schedule.entries().size(), cars.size()), true);
    }
}
