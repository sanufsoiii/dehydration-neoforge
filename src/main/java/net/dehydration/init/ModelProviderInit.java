package net.dehydration.init;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public class ModelProviderInit {

    public static void init(IEventBus modBus) {
        modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(ModelProviderInit::registerItemProperties));
    }

    // Fabric: ModelPredicateProviderRegistry.register, called from onInitializeClient
    private static void registerItemProperties() {
        for (int i = 0; i < ItemInit.FLASK_ITEM_LIST.size(); i++) {
            ItemProperties.register(ItemInit.FLASK_ITEM_LIST.get(i), ResourceLocation.parse("empty"), (stack, world, entity, seed) -> {
                if (stack.get(ItemInit.FLASK_DATA) == null || stack.get(ItemInit.FLASK_DATA).fillLevel() > 0) {
                    return 0.0F;
                } else {
                    return 1.0F;
                }
            });
        }
    }
}
