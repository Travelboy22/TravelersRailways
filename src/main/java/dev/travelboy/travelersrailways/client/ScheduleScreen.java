package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.network.ModNetwork;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.WaitCondition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Edits the list of stops on a Schedule item. */
public class ScheduleScreen extends Screen {
    private static final int ROWS = 7;
    private static final int ROW_H = 24;

    private final InteractionHand hand;
    final List<ScheduleEntry> entries;
    private boolean loop;
    private int scroll;

    public ScheduleScreen(InteractionHand hand, Schedule schedule) {
        super(Component.translatable("travelersrailways.gui.schedule.title"));
        this.hand = hand;
        this.entries = new ArrayList<>(schedule.entries());
        this.loop = schedule.loop();
    }

    private int left() { return width / 2 - 160; }
    private int top() { return Math.max(30, height / 2 - (ROWS * ROW_H) / 2 - 10); }

    @Override
    protected void init() {
        int x = left(), y = top();
        scroll = Math.max(0, Math.min(scroll, entries.size() - ROWS));
        for (int r = 0; r < ROWS && scroll + r < entries.size(); r++) {
            int i = scroll + r;
            int ry = y + r * ROW_H;
            addRenderableWidget(Button.builder(Component.translatable("travelersrailways.gui.edit"), b -> minecraft.setScreen(new StopEditScreen(this, i, entries.get(i))))
                .bounds(x + 220, ry, 40, 20).build());
            Button up = addRenderableWidget(Button.builder(Component.literal("▲"), b -> move(i, -1)).bounds(x + 262, ry, 18, 20).build());
            up.active = i > 0;
            Button down = addRenderableWidget(Button.builder(Component.literal("▼"), b -> move(i, 1)).bounds(x + 281, ry, 18, 20).build());
            down.active = i < entries.size() - 1;
            addRenderableWidget(Button.builder(Component.literal("✕"), b -> { entries.remove(i); rebuildWidgets(); }).bounds(x + 301, ry, 19, 20).build());
        }
        int by = y + ROWS * ROW_H + 4;
        if (entries.size() > ROWS) {
            addRenderableWidget(Button.builder(Component.literal("▲"), b -> { scroll--; rebuildWidgets(); }).bounds(x + 322, y, 16, 20).build()).active = scroll > 0;
            addRenderableWidget(Button.builder(Component.literal("▼"), b -> { scroll++; rebuildWidgets(); }).bounds(x + 322, y + (ROWS - 1) * ROW_H, 16, 20).build()).active = scroll + ROWS < entries.size();
        }
        Button add = addRenderableWidget(Button.builder(Component.translatable("travelersrailways.gui.schedule.add"), b -> {
            entries.add(new ScheduleEntry("", List.of(WaitCondition.time(100))));
            scroll = Math.max(0, entries.size() - ROWS);
            minecraft.setScreen(new StopEditScreen(this, entries.size() - 1, entries.get(entries.size() - 1)));
        }).bounds(x, by, 104, 20).build());
        add.active = entries.size() < Schedule.MAX_ENTRIES;
        addRenderableWidget(Button.builder(loopLabel(), b -> { loop = !loop; b.setMessage(loopLabel()); }).bounds(x + 108, by, 104, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(x + 216, by, 104, 20).build());
    }

    private Component loopLabel() {
        return Component.translatable(loop ? "travelersrailways.gui.schedule.loop_on" : "travelersrailways.gui.schedule.loop_off");
    }

    private void move(int i, int delta) {
        int j = i + delta;
        if (j < 0 || j >= entries.size()) return;
        ScheduleEntry e = entries.remove(i);
        entries.add(j, e);
        rebuildWidgets();
    }

    void setEntry(int index, ScheduleEntry entry) {
        if (index >= 0 && index < entries.size()) entries.set(index, entry);
    }

    void removeEntry(int index) {
        if (index >= 0 && index < entries.size()) entries.remove(index);
    }

    private void save() {
        Schedule s = new Schedule(entries, loop);
        PacketDistributor.sendToServer(new ModNetwork.SaveSchedule(hand == InteractionHand.MAIN_HAND, s.save()));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left(), y = top();
        g.drawCenteredString(font, title, width / 2, y - 18, 0xFFFFFF);
        if (entries.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("travelersrailways.gui.schedule.empty"), width / 2, y + 30, 0xA0A0A0);
        }
        for (int r = 0; r < ROWS && scroll + r < entries.size(); r++) {
            int i = scroll + r;
            ScheduleEntry e = entries.get(i);
            int ry = y + r * ROW_H;
            g.fill(x - 2, ry - 2, x + 218, ry + 22, 0x60000000);
            String name = e.station().isEmpty() ? "?" : e.station();
            g.drawString(font, (i + 1) + ". " + font.plainSubstrByWidth(name, 190), x + 2, ry + 1, 0xFFD27F);
            MutableComponent conds = Component.empty();
            if (e.conditions().isEmpty()) conds.append(Component.translatable("travelersrailways.gui.schedule.no_wait"));
            for (int c = 0; c < e.conditions().size(); c++) {
                if (c > 0) conds.append(", ");
                conds.append(e.conditions().get(c).describe());
            }
            String text = font.plainSubstrByWidth(conds.getString(), 212);
            g.drawString(font, text, x + 4, ry + 11, 0xB0B0B0);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
