package net.dehydration.init;

import net.dehydration.block.entity.CampfireCauldronEntity;
import net.dehydration.fluid.PurifiedWaterFluid;
import net.dehydration.fluid.storage.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public class FluidInit {

    public static final FlowingFluid PURIFIED_FLOWING_WATER = register("dehydration:purified_flowing_water", new PurifiedWaterFluid.Flowing());
    public static final FlowingFluid PURIFIED_WATER = register("dehydration:purified_water", new PurifiedWaterFluid.Still());

    public static void init() {
        // The fluids are registered by the static fields above. Their storages are NeoForge capabilities,
        // registered in registerCapabilities (RegisterCapabilitiesEvent).
    }

    /**
     * Fabric: the FluidStorage registrations from init(). Amounts are in millibuckets, see {@link FluidLevels}.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // BucketItem storages: NeoForge adds FluidBucketWrapper to every item whose class is exactly BucketItem
        // (purified_water_bucket included), as Fabric did.
        // Register empty bottle storage for purified water. Fabric API itself added the same storage for water to
        // GLASS_BOTTLE and POTION (combined providers); NeoForge does not, so EmptyBottleFluidStorage and
        // WaterPotionStorage provide that part.
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new EmptyBottleFluidStorage(stack), Items.GLASS_BOTTLE);
        // Register purified water potion storage
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> PurifiedWaterPotionStorage.find(stack), Items.POTION);
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> WaterPotionStorage.find(stack), Items.POTION);
        // Register flask storage
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new LeatherFlaskFluidStorage(stack), ItemInit.LEATHER_FLASK, ItemInit.IRON_LEATHER_FLASK,
                ItemInit.GOLDEN_LEATHER_FLASK, ItemInit.DIAMOND_LEATHER_FLASK, ItemInit.NETHERITE_LEATHER_FLASK);
        // Register bowl storage
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new BowlFluidStorage(stack), Items.BOWL, ItemInit.WATER_BOWL, ItemInit.PURIFIED_WATER_BOWL);
        // Register campfire cauldron storage
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (world, pos, state, blockEntity, context) -> blockEntity instanceof CampfireCauldronEntity campfireCauldronEntity ? new CampfireCauldronFluidStorage(world, pos, state, campfireCauldronEntity) : null,
                BlockInit.CAMPFIRE_CAULDRON_BLOCK);
        // register copper cauldron fluid storage
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (world, pos, state, be, context) -> new CopperCauldronFluidStorage(world, pos), BlockInit.COPPER_CAULDRON_BLOCK,
                BlockInit.COPPER_WATER_CAULDRON_BLOCK, BlockInit.COPPER_PURIFIED_WATER_CAULDRON_BLOCK);
        // register rainwater collector fluid storage
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (world, pos, state, be, context) -> new RainwaterCollectorFluidStorage(world, pos), BlockInit.RAINWATER_COLLECTOR_BLOCK,
                BlockInit.RAINWATER_WATER_COLLECTOR_BLOCK, BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK);
    }

    private static <T extends Fluid> T register(String id, T value) {
        return (T) Registry.register(BuiltInRegistries.FLUID, id, value);
    }
}
