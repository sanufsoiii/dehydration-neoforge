package net.dehydration.network;

import java.util.ArrayList;
import java.util.List;

import net.dehydration.DehydrationMain;
import net.dehydration.access.ThirstManagerAccess;
import net.dehydration.api.HydrationTemplate;
import net.dehydration.network.packet.ExcludedThirstPacket;
import net.dehydration.network.packet.HydrationTemplatePacket;
import net.dehydration.network.packet.ThirstPacket;
import net.dehydration.thirst.ThirstManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-bound payload handlers (Fabric: ClientPlayNetworking.registerGlobalReceiver in init()). They are registered in
 * {@link ThirstServerPacket} and use only common classes; {@code context.client().execute} became {@code context.enqueueWork}.
 */
public class ThirstClientPacket {

    public static void handleThirstPacket(ThirstPacket payload, IPayloadContext context) {
        int playerId = payload.playerId();
        int thirstLevel = payload.thirstLevel();
        context.enqueueWork(() -> {
            if (context.player().level().getEntity(playerId) instanceof Player playerEntity) {
                ThirstManager thirstManager = ((ThirstManagerAccess) playerEntity).getThirstManager();
                thirstManager.setThirstLevel(thirstLevel);
            }
        });
    }

    public static void handleExcludedThirstPacket(ExcludedThirstPacket payload, IPayloadContext context) {
        int playerId = payload.playerId();
        boolean excludedThirst = payload.excludingThirst();
        context.enqueueWork(() -> {
            if (context.player().level().getEntity(playerId) instanceof Player playerEntity) {
                ((ThirstManagerAccess) playerEntity).getThirstManager().setThirst(excludedThirst);
            }
        });
    }

    public static void handleHydrationTemplatePacket(HydrationTemplatePacket payload, IPayloadContext context) {
        List<HydrationTemplate> hydrationTemplates = new ArrayList<HydrationTemplate>();
        List<Integer> templateList = payload.templateList();

        int count = 0;
        for (int i = 0; i < templateList.size(); i += 2) {
            List<Item> items = new ArrayList<Item>();
            for (int u = 0; u < templateList.get(i + 1); u++) {
                items.add(BuiltInRegistries.ITEM.get(payload.templateIdentifiers().get(count)));
                count++;
            }
            hydrationTemplates.add(new HydrationTemplate(templateList.get(i), items));
        }
        context.enqueueWork(() -> {
            DehydrationMain.CLIENT_HYDRATION_TEMPLATES.clear();
            DehydrationMain.CLIENT_HYDRATION_TEMPLATES.addAll(hydrationTemplates);
        });
    }
}
