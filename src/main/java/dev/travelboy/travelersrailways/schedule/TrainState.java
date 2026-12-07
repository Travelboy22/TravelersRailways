package dev.travelboy.travelersrailways.schedule;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Schedule progress stored on the cart that carries the schedule (in the entity's persistent data, so it is saved
 * with the cart and works for any minecart-based entity from any mod).
 */
public final class TrainState {
    public static final String KEY = "travelersrailways";

    private final Entity carrier;
    private Schedule schedule;
    private int index;
    @Nullable private BlockPos departedFrom;
    private long departedSeen;

    private TrainState(Entity carrier, CompoundTag tag) {
        this.carrier = carrier;
        this.schedule = Schedule.load(tag.getCompound("schedule"));
        this.index = tag.getInt("index");
        this.departedFrom = tag.contains("departed_from") ? BlockPos.of(tag.getLong("departed_from")) : null;
        this.departedSeen = tag.getLong("departed_seen");
        clampIndex();
    }

    public static boolean hasSchedule(Entity e) {
        CompoundTag data = e.getPersistentData();
        return data.contains(KEY) && !data.getCompound(KEY).getCompound("schedule").getList("entries", 10).isEmpty();
    }

    @Nullable
    public static TrainState get(Entity e) {
        if (!hasSchedule(e)) return null;
        return new TrainState(e, e.getPersistentData().getCompound(KEY));
    }

    /** Gives the entity a schedule, starting at its first stop. An empty schedule removes it. */
    public static void apply(Entity e, Schedule schedule) {
        if (schedule == null || schedule.isEmpty()) {
            e.getPersistentData().remove(KEY);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("schedule", schedule.save());
        tag.putInt("index", 0);
        e.getPersistentData().put(KEY, tag);
    }

    public void save() {
        CompoundTag tag = new CompoundTag();
        tag.put("schedule", schedule.save());
        tag.putInt("index", index);
        if (departedFrom != null) tag.putLong("departed_from", departedFrom.asLong());
        tag.putLong("departed_seen", departedSeen);
        carrier.getPersistentData().put(KEY, tag);
    }

    private void clampIndex() {
        if (schedule.isEmpty()) index = 0;
        else if (index < 0 || index >= schedule.entries().size()) index = 0;
    }

    public Entity carrier() { return carrier; }
    public Schedule schedule() { return schedule; }
    public int index() { return index; }

    /** The stop the train is heading to (or waiting at), or null if the schedule has finished. */
    @Nullable
    public ScheduleEntry current() {
        if (schedule.isEmpty() || index < 0) return null;
        return schedule.entries().get(index);
    }

    public void setIndex(int i) {
        index = i;
        clampIndex();
        save();
    }

    /** Moves to the next stop (wrapping around if the schedule loops, otherwise finishing). */
    public void advance() {
        index++;
        if (index >= schedule.entries().size()) index = schedule.loop() ? 0 : -1;
        if (index == -1) {
            // Finished, non-looping schedule: drop it so the train runs freely.
            carrier.getPersistentData().remove(KEY);
            return;
        }
        save();
    }

    public boolean justDeparted(BlockPos pos, long now, int graceTicks) {
        return pos.equals(departedFrom) && now - departedSeen <= graceTicks;
    }

    public void markDeparted(BlockPos pos, long now) {
        departedFrom = pos.immutable();
        departedSeen = now;
        save();
    }

    public void touchDeparted(long now) {
        departedSeen = now;
        save();
    }
}
