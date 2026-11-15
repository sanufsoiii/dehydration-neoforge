package net.dehydration.fluid.storage;

import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.dehydration.item.LeatherFlask;
import net.dehydration.item.component.FlaskComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Fabric: {@code SingleVariantStorage<FluidVariant>} over a {@code ContainerItemContext}; every change was written back
 * with {@code context.exchange} as a new {@code FlaskComponent}. NeoForge: the handler owns the item stack and writes
 * the component to it on EXECUTE ({@link #getContainer()} returns it). The fill and quality levels are read from the
 * stack on every call. One level = one bottle, see {@link FluidLevels}.
 */
public class LeatherFlaskFluidStorage implements IFluidHandlerItem, InsertionSupport {

    private final static Fluid DIRTY_WATER = Fluids.WATER;
    private final static Fluid PURIFIED_WATER = FluidInit.PURIFIED_WATER;

    private final ItemStack container;
    private final LeatherFlask flaskItem;

    public LeatherFlaskFluidStorage(ItemStack container) {
        this.container = container;
        this.flaskItem = (LeatherFlask) container.getItem();
    }

    private int fillLevel() {
        FlaskComponent data = this.container.get(ItemInit.FLASK_DATA);
        return data != null && data.fillLevel() > 0 ? data.fillLevel() : 0;
    }

    private int qualityLevel() {
        FlaskComponent data = this.container.get(ItemInit.FLASK_DATA);
        return data != null && data.fillLevel() > 0 ? data.qualityLevel() : 0;
    }

    /** The stored fluid, {@link Fluids#EMPTY} when the flask is empty. */
    private Fluid variant() {
        if (fillLevel() <= 0) {
            return Fluids.EMPTY;
        }
        return (qualityLevel() > 0) ? DIRTY_WATER : PURIFIED_WATER;
    }

    private int getMaxLevel() {
        return 2 + this.flaskItem.getExtraFillLevel();
    }

    protected boolean canExtract(Fluid fluid) {
        return variant() == fluid && fillLevel() > 0;
    }

    protected boolean canInsert(Fluid fluid) {
        return (fluid == Fluids.WATER || fluid == FluidInit.PURIFIED_WATER) && fillLevel() < getMaxLevel();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !canInsert(resource.getFluid())) {
            return 0;
        }
        int fillLevel = fillLevel();
        int qualityLevel = qualityLevel();
        int levelIncrease = Math.min(FluidLevels.toLevels(resource.getAmount()), getMaxLevel() - fillLevel);
        if (levelIncrease <= 0) {
            return 0;
        }
        if (resource.getFluid() != FluidInit.PURIFIED_WATER) {
            int dirtyAddition = (levelIncrease > fillLevel) ? 2 : 1;
            qualityLevel = Math.min(qualityLevel + dirtyAddition, 2);
        }
        fillLevel += levelIncrease;
        if (action.execute()) {
            this.container.set(ItemInit.FLASK_DATA, new FlaskComponent(fillLevel, qualityLevel));
        }
        return FluidLevels.toAmount(levelIncrease);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !canExtract(resource.getFluid())) {
            return FluidStack.EMPTY;
        }
        return extractLevels(resource.getFluid(), FluidLevels.toLevels(resource.getAmount()), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        Fluid variant = variant();
        if (variant == Fluids.EMPTY || !canExtract(variant)) {
            return FluidStack.EMPTY;
        }
        return extractLevels(variant, FluidLevels.toLevels(maxDrain), action);
    }

    private FluidStack extractLevels(Fluid extracted, int maxLevels, FluidAction action) {
        int fillLevel = fillLevel();
        int qualityLevel = qualityLevel();
        int levelDecrease = Math.min(maxLevels, fillLevel);
        if (levelDecrease <= 0) {
            return FluidStack.EMPTY;
        }
        fillLevel -= levelDecrease;
        if (fillLevel <= 0) {
            fillLevel = 0;
            qualityLevel = 0;
        }
        if (action.execute()) {
            this.container.set(ItemInit.FLASK_DATA, new FlaskComponent(fillLevel, qualityLevel));
        }
        return new FluidStack(extracted, FluidLevels.toAmount(levelDecrease));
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
        Fluid variant = variant();
        return variant == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(variant, FluidLevels.toAmount(fillLevel()));
    }

    @Override
    public int getTankCapacity(int tank) {
        return FluidLevels.toAmount(getMaxLevel());
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }

    /** Fabric: SingleVariantStorage always supports insertion, even when full. */
    @Override
    public boolean supportsInsertion() {
        return true;
    }
}
