package net.dehydration.network;

import java.util.ArrayList;
import java.util.List;

import net.dehydration.DehydrationMain;
import net.dehydration.access.ThirstManagerAccess;
import net.dehydration.network.packet.ExcludedThirstPacket;
import net.dehydration.network.packet.HydrationTemplatePacket;
import net.dehydration.network.packet.ThirstPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ThirstServerPacket {

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, ThirstServerPacket::register);
    }

    // Fabric: PayloadTypeRegistry.playS2C().register(...) here and ClientPlayNetworking.registerGlobalReceiver(...) in
    // ThirstClientPacket.init(). NeoForge registers a payload together with its handler, on both sides. The client handlers
    // in ThirstClientPacket only use common classes, so referencing them here is safe on a dedicated server.
    private static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(ThirstPacket.PACKET_ID, ThirstPacket.PACKET_CODEC, ThirstClientPacket::handleThirstPacket);
        registrar.playToClient(ExcludedThirstPacket.PACKET_ID, ExcludedThirstPacket.PACKET_CODEC, ThirstClientPacket::handleExcludedThirstPacket);
        registrar.playToClient(HydrationTemplatePacket.PACKET_ID, HydrationTemplatePacket.PACKET_CODEC, ThirstClientPacket::handleHydrationTemplatePacket);
    }

    public static void writeS2CExcludedSyncPacket(ServerPlayer serverPlayerEntity, boolean setThirst) {
        PacketDistributor.sendToPlayer(serverPlayerEntity, new ExcludedThirstPacket(serverPlayerEntity.getId(), setThirst));
    }

    public static void writeS2CThirstUpdatePacket(ServerPlayer serverPlayerEntity) {
        PacketDistributor.sendToPlayer(serverPlayerEntity, new ThirstPacket(serverPlayerEntity.getId(), ((ThirstManagerAccess) serverPlayerEntity).getThirstManager().getThirstLevel()));
    }

    public static void writeS2CHydrationTemplateSyncPacket(ServerPlayer serverPlayerEntity) {
        List<Integer> templateList = new ArrayList<Integer>();
        DehydrationMain.HYDRATION_TEMPLATES.forEach((template) -> {
            templateList.add(template.getHydration());
            templateList.add(template.getItems().size());
        });
        List<ResourceLocation> templateIdentifiers = new ArrayList<ResourceLocation>();
        DehydrationMain.HYDRATION_TEMPLATES.forEach((template) -> {
            template.getItems().forEach((item) -> {
                templateIdentifiers.add(BuiltInRegistries.ITEM.getKey(item));
            });
        });
        PacketDistributor.sendToPlayer(serverPlayerEntity, new HydrationTemplatePacket(templateList, templateIdentifiers));
    }
}
