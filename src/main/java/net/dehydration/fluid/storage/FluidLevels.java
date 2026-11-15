package net.dehydration.fluid.storage;

import net.dehydration.init.FluidInit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/**
 * Port helper: unit conversion between the original "levels" and NeoForge millibuckets.
 * <p>
 * Fabric used droplets: BUCKET = 81000, BOTTLE = 27000, so one bucket is exactly three bottles (three cauldron levels).
 * NeoForge uses millibuckets (1000 per bucket), which 3 does not divide. One level is mapped to 1000 / 3 mB rounded
 * down, but the total is computed from the level count, so 3 levels are exactly one bucket:
 * 1 level = 333 mB, 2 = 666, 3 = 1000, 4 = 1333, 6 = 2000. {@link #toLevels(int)} is the exact inverse
 * (the largest level count whose amount fits), so a transfer of N levels always moves N levels on both sides,
 * and a bucket (1000 mB) is worth 3 levels as on Fabric.
 */
public final class FluidLevels {

    public static final int BUCKET = FluidType.BUCKET_VOLUME;

    private FluidLevels() {
    }

    /** Fabric: {@code levels * FluidConstants.BOTTLE}. */
    public static int toAmount(int levels) {
        if (levels <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (long) levels * BUCKET / 3L);
    }

    /** Fabric: {@code (int) (amount / FluidConstants.BOTTLE)}. */
    public static int toLevels(int amount) {
        if (amount <= 0) {
            return 0;
        }
        return (int) (((long) amount * 3L + 2L) / BUCKET);
    }

    public static boolean isWater(FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }

    /** The fluid handler of a single item of this stack (Fabric: {@code ContainerItemContext.withConstant(stack).find(FluidStorage.ITEM)}). */
    @Nullable
    public static IFluidHandlerItem getItemStorage(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
    }

    /**
     * Fabric: {@code Storage#supportsInsertion()}. The storages of this mod answer it themselves ({@link InsertionSupport}),
     * like their Fabric originals. Any other handler (e.g. NeoForge's bucket wrapper) counts as supporting insertion if it
     * would accept purified water or water right now.
     */
    public static boolean supportsInsertion(@Nullable IFluidHandler storage) {
        if (storage == null) {
            return false;
        }
        if (storage instanceof InsertionSupport insertionSupport) {
            return insertionSupport.supportsInsertion();
        }
        return storage.fill(new FluidStack(FluidInit.PURIFIED_WATER, Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE) > 0
                || storage.fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE) > 0;
    }
}
