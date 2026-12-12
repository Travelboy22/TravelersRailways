package dev.travelboy.travelersrailways.stock;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Right-click one car, then a car of another train, to couple the two trains (their nearest ends must be at most
 * two rails apart). Sneak + right-click a car to uncouple the train behind that vehicle.
 */
public class CouplerItem extends Item {
    private static final Map<UUID, UUID> SELECTED = new ConcurrentHashMap<>();

    public CouplerItem(Properties props) {
        super(props);
    }

    static InteractionResult useOnCar(Player player, ItemStack stack, TrainCar car) {
        if (car.level().isClientSide) return InteractionResult.SUCCESS;
        ServerLevel level = (ServerLevel) car.level();
        TrainRegistry reg = TrainRegistry.get(level);
        if (player.isSecondaryUseActive()) {
            SELECTED.remove(player.getUUID());
            boolean ok = reg.uncouple(level, car);
            player.displayClientMessage(Component.translatable(ok ? "travelersrailways.coupler.uncoupled" : "travelersrailways.coupler.cannot_uncouple"), true);
            return InteractionResult.CONSUME;
        }
        UUID first = SELECTED.remove(player.getUUID());
        if (first == null || first.equals(car.getUUID()) || !(level.getEntity(first) instanceof TrainCar a) || a.isRemoved()) {
            SELECTED.put(player.getUUID(), car.getUUID());
            player.displayClientMessage(Component.translatable("travelersrailways.coupler.selected"), true);
            return InteractionResult.CONSUME;
        }
        TrainRegistry.CoupleResult r = reg.couple(level, a, car);
        player.displayClientMessage(Component.translatable("travelersrailways.coupler." + r.name().toLowerCase(java.util.Locale.ROOT)), true);
        if (r == TrainRegistry.CoupleResult.OK && player instanceof net.minecraft.server.level.ServerPlayer sp)
            dev.travelboy.travelersrailways.book.RailwayTrigger.fire(sp, "train_coupled");
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level ctx, List<Component> tooltip, TooltipFlag flag) {
        dev.travelboy.travelersrailways.item.Details.add(tooltip, Component.translatable("item.travelersrailways.coupler.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
