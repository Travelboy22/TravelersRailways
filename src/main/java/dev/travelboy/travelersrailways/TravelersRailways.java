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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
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

    public TravelersRailways(IEventBus modBus, ModContainer container) {
        dev.travelboy.travelersrailways.board.BoardRegistry.init();
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        dev.travelboy.travelersrailways.init.ModRecipes.SERIALIZERS.register(modBus);
        ModTabs.TABS.register(modBus);
        dev.travelboy.travelersrailways.book.BookRegistry.register(modBus);
        dev.travelboy.travelersrailways.stock.StockRegistry.register(modBus);
        modBus.addListener(dev.travelboy.travelersrailways.stock.StockVariants::registerConfigItems);
        container.registerConfig(ModConfig.Type.COMMON, RailConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, dev.travelboy.travelersrailways.config.RailClientConfig.SPEC);
        modBus.addListener(ModNetwork::register);
        modBus.addListener(this::commonSetup);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerRenderers);
            modBus.addListener(dev.travelboy.travelersrailways.client.TrainCarRenderer::registerModels);
            modBus.addListener(dev.travelboy.travelersrailways.client.CurveRenderer::registerModels);
            modBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent e) -> e.registerReloadListener(dev.travelboy.travelersrailways.client.BoardStyle.INSTANCE));
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerItemColors);
            modBus.addListener(dev.travelboy.travelersrailways.client.ClientSetup::registerBlockColors);
            modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(dev.travelboy.travelersrailways.client.ClientSetup::registerItemProperties));
            dev.travelboy.travelersrailways.item.Details.shiftDown = net.minecraft.client.gui.screens.Screen::hasShiftDown;
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurvePreview::onClientTick);
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) ->
                dev.travelboy.travelersrailways.client.LittleLogisticsCurveVisuals.onClientTick());
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurvePreview::onRenderLevel);
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onInteractionKey);
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onClientTick);
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onHighlight);
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.client.CurveClicks::onRenderLevel);
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
                dev.travelboy.travelersrailways.api.RailType type = dev.travelboy.travelersrailways.api.RailTypes.byItem(e.getItemStack());
                if (type == null) return;
                java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
                dev.travelboy.travelersrailways.item.Details.add(lines, dev.travelboy.travelersrailways.rail.RailTypeInfo.tooltip(type));
                e.getToolTip().addAll(Math.min(1, e.getToolTip().size()), lines);
            });
        }

        NeoForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level) RailNetwork.get(level).onBlockChanged(e.getPos(), e.getState());
        });
        NeoForge.EVENT_BUS.addListener(ScheduleItem::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.TrackClearance::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurveVehicles::onJoin);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.TrackClearance::onPlace);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent e) ->
            e.addListener(new dev.travelboy.travelersrailways.stock.LocomotiveFuels()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) {
                RailNetwork.get(level).paths().tick(level);
                dev.travelboy.travelersrailways.stock.TrainRegistry.get(level).tick(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurveRiding::onEntityTick);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.stock.RailProtection::onBreak);
        // A passenger who logs out gets off first: otherwise the game takes their car away with them,
        // out of the middle of the train, until they come back.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity().getRootVehicle() instanceof dev.travelboy.travelersrailways.stock.TrainCar) e.getEntity().stopRiding();
        });
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.block.TrackAnchorBlock::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onLeftClickBlock);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
            NeoForge.EVENT_BUS.addListener(dev.travelboy.travelersrailways.curve.CurvePlacement::onLeftClickEmpty);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) ->
            dev.travelboy.travelersrailways.command.RailCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            RailNetwork.clearAll();
            dev.travelboy.travelersrailways.curve.CurveRiding.clearAll();
            RailSettings.resetAll();
        });
    }

    private void commonSetup(FMLCommonSetupEvent event) {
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
