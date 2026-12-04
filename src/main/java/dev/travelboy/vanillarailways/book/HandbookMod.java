package dev.travelboy.vanillarailways.book;

import dev.travelboy.vanillarailways.VanillaRailways;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import org.cyclops.cyclopscore.infobook.IInfoBookRegistry;
import org.cyclops.cyclopscore.infobook.InfoBookRegistry;
import org.cyclops.cyclopscore.init.ModBase;
import org.cyclops.cyclopscore.proxy.ClientProxyComponent;
import org.cyclops.cyclopscore.proxy.CommonProxyComponent;
import org.cyclops.cyclopscore.proxy.IClientProxy;
import org.cyclops.cyclopscore.proxy.ICommonProxy;

/**
 * The Cyclops Core side of Vanilla Railways, used only for The Railway Handbook: Cyclops Core's infobook belongs to
 * a "mod" object and loads the book's XML through that object's class, so the book needs one from this jar.
 */
public class HandbookMod extends ModBase<HandbookMod> {
    public static final String BOOK_PATH = "/data/" + VanillaRailways.MODID + "/info/railway_handbook.xml";
    private static HandbookMod instance;

    /** Must be created while Vanilla Railways is being constructed (Cyclops Core takes that mod's event bus). */
    public HandbookMod() {
        super(VanillaRailways.MODID, i -> instance = i);
        getRegistryManager().addRegistry(IInfoBookRegistry.class, new InfoBookRegistry());
    }

    public static HandbookMod get() {
        return instance;
    }

    @Override
    protected void setup(FMLCommonSetupEvent event) {
        super.setup(event);
        getRegistryManager().getRegistry(IInfoBookRegistry.class).registerInfoBook(RailwayHandbook.get(), BOOK_PATH);
    }

    @Override
    protected void onRegisterCommands(RegisterCommandsEvent event) {
        // Vanilla Railways registers its own /vanillarailways command
    }

    @Override
    protected IClientProxy constructClientProxy() {
        return new ClientProxyComponent(new CommonProxyComponent() {
            @Override
            public ModBase getMod() {
                return instance;
            }
        }) {
            @Override
            public ModBase getMod() {
                return instance;
            }
        };
    }

    @Override
    protected ICommonProxy constructCommonProxy() {
        return new CommonProxyComponent() {
            @Override
            public ModBase getMod() {
                return instance;
            }
        };
    }
}
