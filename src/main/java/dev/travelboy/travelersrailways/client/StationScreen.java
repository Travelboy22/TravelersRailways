package dev.travelboy.travelersrailways.client;

import dev.travelboy.travelersrailways.network.ModNetwork;
import dev.travelboy.travelersrailways.schedule.StationNames;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Names a station rail. */
public class StationScreen extends Screen {
    private final BlockPos pos;
    private final String initial;
    private EditBox name;

    public StationScreen(BlockPos pos, String initial) {
        super(Component.translatable("travelersrailways.gui.station.title"));
        this.pos = pos;
        this.initial = initial;
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        name = new EditBox(font, cx - 100, cy - 10, 200, 20, Component.translatable("travelersrailways.gui.station.name"));
        name.setMaxLength(StationNames.MAX_LENGTH);
        name.setValue(initial);
        name.setHighlightPos(0); // whole name selected: typing replaces it
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(cx - 100, cy + 20, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(cx + 2, cy + 20, 98, 20).build());
    }

    private void save() {
        PacketDistributor.sendToServer(new ModNetwork.RenameStation(pos, name.getValue()));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("travelersrailways.gui.station.hint"), width / 2, height / 2 - 26, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
