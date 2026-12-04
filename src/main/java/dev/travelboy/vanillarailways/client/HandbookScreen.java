package dev.travelboy.vanillarailways.client;

import dev.travelboy.vanillarailways.VanillaRailways;
import dev.travelboy.vanillarailways.book.HandbookMenu;
import dev.travelboy.vanillarailways.book.RailwayHandbook;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import org.cyclops.cyclopscore.infobook.ScreenInfoBook;

/** The open Railway Handbook: two pages side by side, drawn by Cyclops Core's infobook. */
public class HandbookScreen extends ScreenInfoBook<HandbookMenu> {
    public HandbookScreen(HandbookMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, RailwayHandbook.get());
    }

    @Override protected int getGuiWidth() { return 283; }
    @Override protected int getGuiHeight() { return 180; }
    @Override protected int getPageWidth() { return 142; }
    @Override protected int getPageYOffset() { return 9; }
    @Override protected int getFootnoteOffsetX() { return -2; }
    @Override protected int getFootnoteOffsetY() { return -8; }
    @Override protected int getPrevNextOffsetY() { return 7; }
    @Override protected int getPrevNextOffsetX() { return 16; }
    @Override protected int getOffsetXForPageBase(int page) { return page == 0 ? 20 : 10; }

    @Override
    public void init() {
        super.init();
        ((net.minecraft.client.gui.components.AbstractWidget) (Object) buttonExternal).visible = false; // no web version of this book
    }

    @Override
    protected void applyNavigation() {
        super.applyNavigation();
        if (buttonExternal != null) ((net.minecraft.client.gui.components.AbstractWidget) (Object) buttonExternal).visible = false;
    }

    @Override
    public int getTitleColor() {
        return 0x2E5B3C; // railway green
    }

    @Override
    public void playPageFlipSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    @Override
    public void playPagesFlipSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9F));
    }

    @Override
    protected ResourceLocation constructGuiTexture() {
        return ResourceLocation.fromNamespaceAndPath(VanillaRailways.MODID, "textures/gui/railway_handbook.png");
    }
}
