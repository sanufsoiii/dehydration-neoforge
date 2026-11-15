package net.dehydration;

import me.shedaniel.autoconfig.AutoConfig;
import net.dehydration.config.DehydrationConfig;
import net.dehydration.init.ModelProviderInit;
import net.dehydration.init.RenderInit;
import net.dehydration.port.assets.AssetNotice;
import net.dehydration.port.assets.OriginalAssetsPackFinder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(value = DehydrationMain.MOD_ID, dist = Dist.CLIENT)
public class DehydrationClient {

    private static final Logger LOGGER = LoggerFactory.getLogger("dehydration");
    private static boolean titleReached = false;

    public DehydrationClient(IEventBus modBus, ModContainer container) {
        // Fabric: ModMenuIntegration
        container.registerExtensionPoint(IConfigScreenFactory.class, (mc, parent) -> AutoConfig.getConfigScreen(DehydrationConfig.class, parent).get());

        ModelProviderInit.init(modBus);
        RenderInit.init(modBus);
        // Fabric: ThirstClientPacket.init() registered the client receivers here. On NeoForge the client-bound
        // payloads and their handlers (ThirstClientPacket) are registered together in ThirstServerPacket.

        // Original ARR assets from the player's own jar in resourcepacks/ (never bundled, never downloaded).
        modBus.addListener(AddPackFindersEvent.class, OriginalAssetsPackFinder::onAddPackFinders);

        // Port self-check: log when the title screen is reached, optionally exit (runClientSmoke).
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Opening.class, DehydrationClient::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Opening.class, AssetNotice::onScreenOpening);
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (titleReached || !(event.getNewScreen() instanceof TitleScreen)) {
            return;
        }
        titleReached = true;
        LOGGER.info("[dehydration-port] TITLE_SCREEN_REACHED");
        if (Boolean.getBoolean("dehydration.port.exitOnTitle")) {
            Thread exitThread = new Thread(() -> {
                try {
                    Thread.sleep(5000L);
                } catch (InterruptedException ignored) {
                }
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().stop());
            }, "dehydration-port-smoke-exit");
            exitThread.setDaemon(true);
            exitThread.start();
        }
    }

}
