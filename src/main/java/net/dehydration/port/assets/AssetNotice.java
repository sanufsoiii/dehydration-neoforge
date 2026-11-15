package net.dehydration.port.assets;

import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Replaces the first TitleScreen of the session with {@link MissingAssetsScreen} when the original jar is missing. */
public final class AssetNotice {

    private static final Logger LOGGER = LoggerFactory.getLogger("dehydration");
    private static boolean handled = false;

    private AssetNotice() {
    }

    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (handled || !(event.getNewScreen() instanceof TitleScreen title)) {
            return;
        }
        handled = true;
        if (OriginalAssetsLocator.find().isPresent() || AssetNoticeSettings.dontShowAgain()) {
            return;
        }
        // Also shown in the smoke test (it exits by itself a few seconds later), so the screen itself gets exercised.
        LOGGER.info("[dehydration-port] ASSET_NOTICE_SHOWN");
        event.setNewScreen(new MissingAssetsScreen(title));
    }
}
