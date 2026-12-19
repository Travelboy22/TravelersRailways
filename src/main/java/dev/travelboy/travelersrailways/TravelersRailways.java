package dev.travelboy.travelersrailways;

import com.mojang.logging.LogUtils;
import dev.travelboy.travelersrailways.api.RailSettings;
import dev.travelboy.travelersrailways.config.RailConfig;
import dev.travelboy.travelersrailways.init.*;
import dev.travelboy.travelersrailways.item.ScheduleItem;
import dev.travelboy.travelersrailways.network.ModNetwork;
import dev.travelboy.travelersrailways.rail.RailNetwork;
import dev.travelboy.travelersrailways.train.Trains;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Mod entry point: registers blocks, items, block entities, recipes, the creative tab, the Railway Handbook,
 * rolling stock and the configs on the mod bus, and connects the optional integrations (Little Logistics,
 * Railcraft Reborn) in common setup. KubeJS hooks itself in through kubejs.plugins.txt.
 */
@Mod(TravelersRailways.MODID)
public class TravelersRailways {
    public static final String MODID = "travelersrailways";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TravelersRailways() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        dev.travelboy.travelersrailways.board.BoardRegistry.init();
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModTabs.TABS.register(modBus);
        dev.travelboy.travelersrailways.init.ModRecipes.SERIALIZERS.register(modBus);
        dev.travelboy.travelersrailways.book.BookRegistry.register(modBus);
        dev.travelboy.travelersrailways.stock.StockRegistry.register(modBus);
        modBus.addListener(dev.travelboy.travelersrailways.stock.StockVariants::registerConfigItems);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RailConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, dev.travelboy.travelersrailways.config.RailClientConfig.SPEC);
        modBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level) RailNetwork.get(level).onBlockChanged(e.getPos(), e.getState());
        });
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.LevelTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && e.level instanceof net.minecraft.server.level.ServerLevel sl)
            {
                dev.travelboy.travelersrailways.rail.RailNetwork.get(sl).paths().tick(sl);
                dev.travelboy.travelersrailways.stock.TrainRegistry.get(sl).tick(sl);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(ScheduleItem::onEntityInteract);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.TrackClearance::onRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurveVehicles::onJoin);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.TrackClearance::onPlace);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.AddReloadListenerEvent e) ->
            e.addListener(new dev.travelboy.travelersrailways.stock.LocomotiveFuels()));
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.stock.RailProtection::onBreak);
        // A passenger who logs out gets off first: otherwise the game takes their car away with them,
        // out of the middle of the train, until they come back.
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity().getRootVehicle() instanceof dev.travelboy.travelersrailways.stock.TrainCar) e.getEntity().stopRiding();
        });
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.block.TrackAnchorBlock::onRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onRightClickItem);
        MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onLeftClickBlock);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onLeftClickEmpty);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) ->
            dev.travelboy.travelersrailways.command.RailCommands.register(e.getDispatcher()));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerRenderers);
            modBus.addListener(dev.travelboy.travelersrailways.client.TrainCarRenderer::registerModels);
            modBus.addListener(dev.travelboy.travelersrailways.client.CurveRenderer::registerModels);
            modBus.addListener((net.minecraftforge.client.event.RegisterClientReloadListenersEvent e) -> e.registerReloadListener(dev.travelboy.travelersrailways.client.BoardStyle.INSTANCE));
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerItemColors);
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerBlockColors);
            modBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(dev.travelboy.travelersrailways.client.ClientSetup::registerItemProperties));
            dev.travelboy.travelersrailways.item.Details.shiftDown = net.minecraft.client.gui.screens.Screen::hasShiftDown;
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurvePreview::onClientTick);
            MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
                if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) dev.travelboy.travelersrailways.client.LittleLogisticsCurveVisuals.onClientTick();
            });
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurvePreview::onRenderLevel);
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onInteractionKey);
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onClientTick);
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onHighlight);
            MinecraftForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onRenderLevel);
            MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.ItemTooltipEvent e) -> {
                dev.travelboy.travelersrailways.api.RailType type = dev.travelboy.travelersrailways.api.RailTypes.byItem(e.getItemStack());
                if (type == null) return;
                java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
                dev.travelboy.travelersrailways.item.Details.add(lines, dev.travelboy.travelersrailways.rail.RailTypeInfo.tooltip(type));
                e.getToolTip().addAll(Math.min(1, e.getToolTip().size()), lines);
            });
        }
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            RailNetwork.clearAll();
            dev.travelboy.travelersrailways.curve.CurveRiding.clearAll();
            RailSettings.resetAll();
        });
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        ModNetwork.register();
        event.enqueueWork(() -> {
            Trains.register(new dev.travelboy.travelersrailways.stock.StockTrainAdapter());
            if (ModList.get().isLoaded("littlelogistics")) {
                try {
                    Trains.register(new dev.travelboy.travelersrailways.compat.littlelogistics.LittleLogisticsAdapter());
                    LOGGER.info("Traveler's Railways: Little Logistics trains supported");
                } catch (Throwable t) {
                    LOGGER.error("Traveler's Railways: Little Logistics support failed to load", t);
                }
            }
            if (ModList.get().isLoaded("railcraft")) {
                try {
                    Trains.register(new dev.travelboy.travelersrailways.compat.railcraft.RailcraftAdapter());
                    LOGGER.info("Traveler's Railways: Railcraft Reborn trains supported");
                } catch (Throwable t) {
                    LOGGER.error("Traveler's Railways: Railcraft Reborn support failed to load", t);
                }
            }
        });
    }
}
