package net.dehydration.fluid.storage;

import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Fabric: {@code ExtractionOnlyStorage<FluidVariant>, SingleSlotStorage<FluidVariant>} on a {@code ContainerItemContext}.
 * NeoForge: the handler owns the stack and turns it into a glass bottle on EXECUTE. One bottle = one level, see {@link FluidLevels}.
 */
public class PurifiedWaterPotionStorage implements IFluidHandlerItem, InsertionSupport {
    private static final Fluid CONTAINED_FLUID = FluidInit.PURIFIED_WATER;
    private static final int CONTAINED_AMOUNT = FluidLevels.toAmount(1);

    @Nullable
    public static PurifiedWaterPotionStorage find(ItemStack stack) {
        return isPurifiedWaterPotion(stack) ? new PurifiedWaterPotionStorage(stack) : null;
    }

    private static boolean isPurifiedWaterPotion(ItemStack stack) {
        if (!stack.is(Items.POTION)) {
            return false;
        }
        Optional<Holder<Potion>> potion = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion();
        return potion.isPresent() && potion.get() == ItemInit.PURIFIED_WATER;
    }

    private ItemStack container;

    private PurifiedWaterPotionStorage(ItemStack container) {
        this.container = container;
    }

    private boolean isPurifiedWaterPotion() {
        return isPurifiedWaterPotion(container);
    }

    private ItemStack mapToGlassBottle() {
        ItemStack newStack = container.copy();
        newStack.set(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        return newStack.transmuteCopy(Items.GLASS_BOTTLE, 1);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isPurifiedWaterPotion()) {
            return FluidStack.EMPTY;
        }

        if (resource.is(CONTAINED_FLUID) && FluidLevels.toLevels(resource.getAmount()) >= 1) {
            if (action.execute()) {
                this.container = mapToGlassBottle();
            }
            return new FluidStack(CONTAINED_FLUID, CONTAINED_AMOUNT);
        }

        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return drain(new FluidStack(CONTAINED_FLUID, Math.max(maxDrain, 0)), action);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        // Extraction only
        return 0;
    }

    @Override
    public ItemStack getContainer() {
        return this.container;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (isPurifiedWaterPotion()) {
            return new FluidStack(CONTAINED_FLUID, CONTAINED_AMOUNT);
        } else {
            return FluidStack.EMPTY;
        }
    }

    @Override
    public int getTankCapacity(int tank) {
        return isPurifiedWaterPotion() ? CONTAINED_AMOUNT : 0;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(CONTAINED_FLUID);
    }

    /** Fabric: ExtractionOnlyStorage */
    @Override
    public boolean supportsInsertion() {
        return false;
    }

    @Override
    public String toString() {
        return "PurifiedWaterPotionStorage[" + container + "]";
    }
}
