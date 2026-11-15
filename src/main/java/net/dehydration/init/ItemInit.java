package net.dehydration.init;

import net.dehydration.DehydrationMain;
import net.dehydration.item.HandbookItem;
import net.dehydration.item.LeatherFlask;
import net.dehydration.item.WaterBowlItem;
import net.dehydration.item.component.FlaskComponent;
import net.dehydration.item.storage.BambooPumpItemStorage;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public class ItemInit {
    // Item Group
    public static final ResourceKey<CreativeModeTab> DEHYDRATION_ITEM_GROUP = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.fromNamespaceAndPath("dehydration", "item_group"));
    // Fabric: one ItemGroupEvents.modifyEntriesEvent listener per item; their registration order is the tab order.
    private static final List<Item> ITEM_GROUP_ENTRIES = new ArrayList<>();
    // Map and List
    private static final Map<ResourceLocation, Item> ITEMS = new LinkedHashMap<>();
    public static final List<Item> FLASK_ITEM_LIST = new ArrayList<Item>();
    // Components
    public static final DataComponentType<Integer> COOLDOWN = registerComponent("cooldown", builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DataComponentType<FlaskComponent> FLASK_DATA = registerComponent("fill_level", builder -> builder.persistent(FlaskComponent.CODEC).networkSynchronized(FlaskComponent.PACKET_CODEC));
    // Flasks
    public static final Item LEATHER_FLASK = register("leather_flask", new LeatherFlask(0, new Item.Properties().stacksTo(1)));
    public static final Item IRON_LEATHER_FLASK = register("iron_leather_flask", new LeatherFlask(1, new Item.Properties().stacksTo(1)));
    public static final Item GOLDEN_LEATHER_FLASK = register("golden_leather_flask", new LeatherFlask(2, new Item.Properties().stacksTo(1)));
    public static final Item DIAMOND_LEATHER_FLASK = register("diamond_leather_flask", new LeatherFlask(3, new Item.Properties().stacksTo(1)));
    public static final Item NETHERITE_LEATHER_FLASK = register("netherite_leather_flask", new LeatherFlask(4, new Item.Properties().stacksTo(1).fireResistant()));
    // Potion
    public static final Holder<Potion> PURIFIED_WATER = registerPotion("purified_water", new Potion(new MobEffectInstance[0]));
    public static final Holder<Potion> HYDRATION = registerPotion("hydration", new Potion(new MobEffectInstance(EffectInit.HYDRATION, 900)));
    // Handbook
    public static final Item HANDBOOK = register("handbook", new HandbookItem(new Item.Properties()));
    // Bucket
    public static final Item PURIFIED_BUCKET = register("purified_water_bucket", new BucketItem(FluidInit.PURIFIED_WATER, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    // Bowl
    public static final Item WATER_BOWL = register("water_bowl", new WaterBowlItem(new Item.Properties().stacksTo(1), true));
    public static final Item PURIFIED_WATER_BOWL = register("purified_water_bowl", new WaterBowlItem(new Item.Properties().stacksTo(1), false));

    private static Item register(String name, Item item) {
        addToItemGroup(item);
        ITEMS.put(DehydrationMain.identifierOf(name), item);
        if (name.contains("flask")) {
            FLASK_ITEM_LIST.add(item);
        }
        return item;
    }

    /** Adds an item to the end of the Dehydration creative tab (Fabric: ItemGroupEvents.modifyEntriesEvent). */
    public static void addToItemGroup(Item item) {
        ITEM_GROUP_ENTRIES.add(item);
    }

    private static Holder<Potion> registerPotion(String name, Potion potion) {
        return Registry.registerForHolder(BuiltInRegistries.POTION, ResourceLocation.parse(name), potion);
    }

    private static <T> DataComponentType<T> registerComponent(String id, UnaryOperator<DataComponentType.Builder<T>> builderOperator) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, builderOperator.apply(DataComponentType.builder()).build());
    }

    public static void init() {
        // Fabric: FabricItemGroup.builder(); the entries come from the list filled by register()/addToItemGroup()
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, DEHYDRATION_ITEM_GROUP,
                CreativeModeTab.builder().icon(() -> new ItemStack(ItemInit.LEATHER_FLASK)).title(Component.translatable("item.dehydration.item_group"))
                        .displayItems((parameters, output) -> ITEM_GROUP_ENTRIES.forEach(output::accept)).build());
        for (ResourceLocation id : ITEMS.keySet()) {
            Registry.register(BuiltInRegistries.ITEM, id, ITEMS.get(id));
        }
        // Item storage for the bamboo pump: see registerCapabilities
    }

    /**
     * Fabric: {@code ItemStorage.SIDED.registerForBlockEntities(... BambooPumpItemStorage ..., BAMBOO_PUMP_ENTITY)} in init().
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BlockInit.BAMBOO_PUMP_ENTITY, (blockEntity, context) -> new BambooPumpItemStorage(blockEntity));
    }

}
