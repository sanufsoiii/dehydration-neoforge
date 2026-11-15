package net.dehydration.init;

import net.dehydration.DehydrationMain;
import net.dehydration.data.DataLoader;
import net.dehydration.network.ThirstServerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

public class JsonReaderInit {

    public static void init() {
        // Fabric: ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new DataLoader())
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, event -> event.addListener(new DataLoader()));
        // Fabric: ServerLifecycleEvents.END_DATA_PACK_RELOAD. NeoForge fires OnDatapackSyncEvent without a player at the end
        // of PlayerList.reloadResources(), i.e. only after a successful /reload (with a player it is the login sync, which
        // EventInit already handles). There is no event for a failed reload, so the original "Failed to reload" log line
        // has no counterpart; vanilla logs the failure itself.
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            if (event.getPlayer() != null) {
                return;
            }
            for (ServerPlayer player : event.getPlayerList().getPlayers()) {
                ThirstServerPacket.writeS2CHydrationTemplateSyncPacket(player);
            }
            DehydrationMain.LOGGER.info("Finished reload on {}", Thread.currentThread());
        });
    }
}
