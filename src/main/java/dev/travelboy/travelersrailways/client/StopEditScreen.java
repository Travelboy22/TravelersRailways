package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.schedule.ConditionType;
import dev.travelboy.travelersrailways.schedule.Schedule;
import dev.travelboy.travelersrailways.schedule.ScheduleEntry;
import dev.travelboy.travelersrailways.schedule.StationNames;
import dev.travelboy.travelersrailways.schedule.WaitCondition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Edits one stop: the station name and its wait conditions. */
public class StopEditScreen extends Screen {
    private static final int ROW_H = 24;

    private final ScheduleScreen parent;
    private final int index;
    private String station;
    private final List<ConditionType> types = new ArrayList<>();
    private final List<String> values = new ArrayList<>();
    private EditBox stationBox;

    public StopEditScreen(ScheduleScreen parent, int index, ScheduleEntry entry) {
        super(Component.translatable("travelersrailways.gui.stop.title", index + 1));
        this.parent = parent;
        this.index = index;
        this.station = entry.station();
        for (WaitCondition c : entry.conditions()) {
            types.add(c.type());
            values.add(c.type().usesTicks ? formatSeconds(c.ticks()) : c.text());
        }
    }

    private static String formatSeconds(int ticks) {
        if (ticks % 20 == 0) return Integer.toString(ticks / 20);
        return String.format(Locale.ROOT, "%.2f", ticks / 20.0);
    }

    private int left() { return width / 2 - 150; }
    private int top() { return Math.max(24, height / 2 - 110); }

    @Override
    protected void init() {
        int x = left(), y = top();
        stationBox = new EditBox(font, x, y + 12, 300, 20, Component.translatable("travelersrailways.gui.stop.station"));
        stationBox.setMaxLength(StationNames.MAX_LENGTH);
        stationBox.setValue(station);
        stationBox.setResponder(s -> station = s);
        addRenderableWidget(stationBox);

        int cy = y + 50;
        for (int i = 0; i < types.size(); i++) {
            final int idx = i;
            int ry = cy + i * ROW_H;
            addRenderableWidget(Button.builder(Component.translatable(types.get(i).translationKey()), b -> {
                ConditionType t = types.get(idx).next();
                types.set(idx, t);
                values.set(idx, t.usesTicks ? "5" : "");
                rebuildWidgets();
            }).bounds(x, ry, 150, 20).build());
            ConditionType t = types.get(i);
            if (t.usesTicks || t.usesText) {
                EditBox box = new EditBox(font, x + 154, ry, 120, 20, Component.empty());
                box.setMaxLength(StationNames.MAX_LENGTH);
                box.setValue(values.get(i));
                if (t.usesTicks) box.setFilter(s -> s.matches("[0-9]*\\.?[0-9]*"));
                box.setResponder(s -> values.set(idx, s));
                addRenderableWidget(box);
            }
            addRenderableWidget(Button.builder(Component.literal("✕"), b -> {
                types.remove(idx);
                values.remove(idx);
                rebuildWidgets();
            }).bounds(x + 280, ry, 20, 20).build());
        }
        int by = cy + types.size() * ROW_H + 4;
        Button add = addRenderableWidget(Button.builder(Component.translatable("travelersrailways.gui.stop.add_condition"), b -> {
            types.add(ConditionType.TIME);
            values.add("5");
            rebuildWidgets();
        }).bounds(x, by, 148, 20).build());
        add.active = types.size() < Schedule.MAX_CONDITIONS;

        int fy = Math.max(by + 30, height - 30);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done()).bounds(x, fy, 98, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("travelersrailways.gui.stop.delete"), b -> {
            parent.removeEntry(index);
            minecraft.setScreen(parent);
        }).bounds(x + 101, fy, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> minecraft.setScreen(parent)).bounds(x + 202, fy, 98, 20).build());
        setInitialFocus(stationBox);
    }

    private void done() {
        List<WaitCondition> conds = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            ConditionType t = types.get(i);
            String v = values.get(i).trim();
            int ticks = 0;
            if (t.usesTicks) {
                try {
                    ticks = Math.max(0, Math.round(Float.parseFloat(v.isEmpty() ? "0" : v) * 20));
                } catch (NumberFormatException ignored) {
                }
            }
            conds.add(new WaitCondition(t, ticks, t.usesText ? v : ""));
        }
        parent.setEntry(index, new ScheduleEntry(StationNames.clean(station), conds));
        minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int x = left(), y = top();
        g.drawCenteredString(font, title, width / 2, y - 14, 0xFFFFFF);
        g.drawString(font, Component.translatable("travelersrailways.gui.stop.station"), x, y + 1, 0xA0A0A0);
        g.drawString(font, Component.translatable("travelersrailways.gui.stop.conditions"), x, y + 39, 0xA0A0A0);
        if (types.isEmpty()) g.drawString(font, Component.translatable("travelersrailways.gui.schedule.no_wait"), x + 154, y + 50 + 6, 0x808080);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
