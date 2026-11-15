package net.dehydration.fluid.storage;

import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Fabric: {@code SingleVariantStorage<FluidVariant>} that exchanged the bowl item through its {@code ContainerItemContext}.
 * NeoForge: the handler replaces its own stack on EXECUTE and returns it from {@link #getContainer()}.
 * A bowl holds two levels (two bottles), see {@link FluidLevels}.
 */
public class BowlFluidStorage implements IFluidHandlerItem, InsertionSupport {

    private final static int BOWL_LEVELS = 2;
    private final static int BOWL_CAPACITY = FluidLevels.toAmount(BOWL_LEVELS);

    private ItemStack stack;

    public BowlFluidStorage(ItemStack stack) {
        this.stack = stack;
    }

    public boolean isResourceBlank() {
        return stack.is(Items.BOWL);
    }

    public Fluid getResource() {
        if (stack.is(ItemInit.WATER_BOWL)) {
            return Fluids.WATER;
        } else if (stack.is(ItemInit.PURIFIED_WATER_BOWL)) {
            return FluidInit.PURIFIED_WATER;
        }
        return Fluids.EMPTY;
    }

    public int getAmount() {
        return (stack.is(ItemInit.WATER_BOWL) || stack.is(ItemInit.PURIFIED_WATER_BOWL)) ? BOWL_CAPACITY : 0;
    }

    protected boolean canExtract(Fluid variant) {
        if (variant == Fluids.WATER) {
            return stack.is(ItemInit.WATER_BOWL) || stack.is(ItemInit.PURIFIED_WATER_BOWL);
        } else if (variant == FluidInit.PURIFIED_WATER) {
            return stack.is(ItemInit.PURIFIED_WATER_BOWL);
        }
        return false;
    }

    protected boolean canInsert(Fluid variant) {
        return stack.is(Items.BOWL) && (variant == Fluids.WATER || variant == FluidInit.PURIFIED_WATER);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !canInsert(resource.getFluid())) {
            return 0;
        }
        if (FluidLevels.toLevels(resource.getAmount()) < BOWL_LEVELS) {
            return 0;
        }

        if (action.execute()) {
            this.stack = new ItemStack(resource.is(FluidInit.PURIFIED_WATER) ? ItemInit.PURIFIED_WATER_BOWL : ItemInit.WATER_BOWL);
        }
        return BOWL_CAPACITY;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !canExtract(resource.getFluid())) {
            return FluidStack.EMPTY;
        }
        return extract(resource.getFluid(), resource.getAmount(), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        Fluid resource = getResource();
        if (resource == Fluids.EMPTY || !canExtract(resource)) {
            return FluidStack.EMPTY;
        }
        return extract(resource, maxDrain, action);
    }

    private FluidStack extract(Fluid extracted, int maxAmount, FluidAction action) {
        if (FluidLevels.toLevels(maxAmount) < BOWL_LEVELS) {
            return FluidStack.EMPTY;
        }

        if (action.execute()) {
            this.stack = new ItemStack(Items.BOWL);
        }
        return new FluidStack(extracted, BOWL_CAPACITY);
    }

    @Override
    public ItemStack getContainer() {
        return this.stack;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        Fluid resource = getResource();
        return resource == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(resource, getAmount());
    }

    @Override
    public int getTankCapacity(int tank) {
        return BOWL_CAPACITY;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }

    /** Fabric: SingleVariantStorage always supports insertion (also for a filled bowl). */
    @Override
    public boolean supportsInsertion() {
        return true;
    }
}
