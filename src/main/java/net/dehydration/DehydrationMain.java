package net.dehydration;

import net.dehydration.api.DehydrationAPI;
import net.dehydration.api.HydrationTemplate;
import net.dehydration.block.entity.CauldronBehaviorAccess;
import net.dehydration.block.entity.CopperCauldronBehavior;
import net.dehydration.block.entity.DispenserBehaviorAccess;
import net.dehydration.block.entity.RainwaterCollectorBehavior;
import net.dehydration.init.*;
import net.dehydration.network.ThirstServerPacket;
import net.dehydration.port.smoke.ServerSmoke;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.language.ModFileScanData;
import net.neoforged.neoforge.registries.RegisterEvent;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.Type;

@Mod(DehydrationMain.MOD_ID)
public class DehydrationMain {

    public static final String MOD_ID = "dehydration";

    public static final Logger LOGGER = LogManager.getLogger("Dehydration");

    // map for storing attributes before logging into a server
    public static final List<HydrationTemplate> HYDRATION_TEMPLATES = new ArrayList<HydrationTemplate>();
    public static final List<HydrationTemplate> CLIENT_HYDRATION_TEMPLATES = new ArrayList<HydrationTemplate>();

    private static boolean registerStarted = false;
    private static volatile boolean contentRegistered = false;

    public DehydrationMain(IEventBus modBus) {
        // Config first: everything below may read ConfigInit.CONFIG.
        ConfigInit.init();

        // Vanilla registries are unfrozen for the whole RegisterEvent phase. The *Init classes register
        // their content from static fields (Fabric style), so they are class-loaded inside that phase.
        modBus.addListener(RegisterEvent.class, DehydrationMain::onRegister);
        modBus.addListener(FMLCommonSetupEvent.class, DehydrationMain::onCommonSetup);
        // Method references only: calling a static method of a *Init class here would class-load it (and run its
        // Registry.register static initializers) outside RegisterEvent.
        modBus.addListener(RegisterCapabilitiesEvent.class, ItemInit::registerCapabilities);
        modBus.addListener(RegisterCapabilitiesEvent.class, FluidInit::registerCapabilities);
        ThirstServerPacket.init(modBus);

        // Same order as the original onInitialize() for everything that is not registry content.
        CommandInit.init();
        CompatInit.init();
        EventInit.init();
        JsonReaderInit.init();

        // Port self-check for the dedicated server (runServerSmoke), off unless -Ddehydration.port.serverSmoke=true.
        if (Boolean.getBoolean("dehydration.port.serverSmoke")) {
            ServerSmoke.register(NeoForge.EVENT_BUS);
        }
    }

    private static void onRegister(RegisterEvent event) {
        if (registerStarted) {
            return;
        }
        registerStarted = true;
        // Same order as the original onInitialize()
        BlockInit.init();
        EffectInit.init();
        ItemInit.init();
        FluidInit.init();
        SoundInit.init();
        TagInit.init();
        contentRegistered = true;
    }

    /**
     * True once the mod's blocks, items and fluids exist. Used by mixins into vanilla code that can run during
     * {@code Bootstrap.bootStrap()}, which on NeoForge happens before any mod is loaded.
     */
    public static boolean isContentRegistered() {
        return contentRegistered;
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // On Fabric these ran from BootstrapMixin right after DispenseItemBehavior.bootStrap(). On NeoForge
            // Bootstrap.bootStrap() runs before mods are loaded (the items do not exist yet), so they run here,
            // on the main thread, before any world is loaded.
            DispenserBehaviorAccess.registerDefaults();
            CauldronBehaviorAccess.registerBehavior();
            CopperCauldronBehavior.registerBehavior();
            RainwaterCollectorBehavior.registerBehavior();
            // Fabric: CauldronBehaviorMixin added this at the tail of CauldronInteraction.addDefaultInteractions for
            // the four vanilla maps during bootstrap. The mixin stays for later callers (see the mixin).
            for (CauldronInteraction.InteractionMap interactionMap : List.of(CauldronInteraction.EMPTY, CauldronInteraction.WATER, CauldronInteraction.LAVA,
                    CauldronInteraction.POWDER_SNOW)) {
                interactionMap.map().put(ItemInit.PURIFIED_BUCKET, CauldronInteraction.FILL_WATER);
            }

            loadApiImplementations();
        });
    }

    /**
     * Fabric: {@code FabricLoader.getEntrypointContainers("dehydration", DehydrationAPI.class)}. NeoForge has no custom
     * entrypoints, so every concrete class of a loaded mod that directly implements {@link DehydrationAPI} is
     * instantiated (public no-argument constructor), in mod load order.
     */
    private static void loadApiImplementations() {
        Type apiType = Type.getType(DehydrationAPI.class);
        for (ModFileScanData scanData : ModList.get().getAllScanData()) {
            for (ModFileScanData.ClassData classData : scanData.getClasses()) {
                if (!classData.interfaces().contains(apiType)) {
                    continue;
                }
                String id = scanData.getIModInfoData().stream().map(IModFileInfo::getMods).flatMap(List::stream).map(IModInfo::getModId).findFirst()
                        .orElse(classData.clazz().getClassName());
                try {
                    Class<?> clazz = Class.forName(classData.clazz().getClassName(), true, DehydrationMain.class.getClassLoader());
                    if (clazz.isInterface() || Modifier.isAbstract(clazz.getModifiers())) {
                        continue;
                    }
                    DehydrationAPI api = (DehydrationAPI) clazz.getDeclaredConstructor().newInstance();
                    api.registerDrinkEvent();
                    api.registerFluidBehaviors();
                } catch (Throwable exception) {
                    LOGGER.log(Level.ERROR, "Mod {} is providing a broken DehydrationAPI implementation", id, exception);
                }
            }
        }
    }

    public static ResourceLocation identifierOf(String name) {
        return ResourceLocation.fromNamespaceAndPath("dehydration", name);
    }

}
