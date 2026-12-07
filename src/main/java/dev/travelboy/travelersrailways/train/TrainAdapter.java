package dev.travelboy.travelersrailways.train;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.List;
import java.util.UUID;

/**
 * How Traveler's Railways sees one kind of train. The vanilla adapter treats every cart as its own train; integrations
 * (Little Logistics, Railcraft Reborn, ...) group linked cars and pause/resume their locomotives.
 */
public interface TrainAdapter {
    /** True if this adapter is responsible for the cart. */
    boolean handles(AbstractMinecart cart);

    /** All cars of the cart's train, including the cart itself. */
    List<AbstractMinecart> cars(AbstractMinecart cart);

    /** A stable id for the train (used when no car carries a schedule). */
    UUID trainId(AbstractMinecart cart);

    /** Called every tick while the train must stand still. */
    void hold(List<AbstractMinecart> cars, AbstractMinecart anchor);

    /** Called once when the train may continue, travelling in {@code direction}. */
    void release(List<AbstractMinecart> cars, AbstractMinecart anchor, Direction direction);
}
