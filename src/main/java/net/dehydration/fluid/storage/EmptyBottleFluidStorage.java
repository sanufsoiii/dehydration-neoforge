package net.dehydration.fluid.storage;

import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Port replacement for the two Fabric {@code EmptyItemFluidStorage}s on {@code Items.GLASS_BOTTLE}: Fabric API's own
 * (water -> water bottle) and the original mod's (purified water -> purified water bottle), combined. Insertion only;
 * one level (one bottle, see {@link FluidLevels}) turns the bottle into the potion, keeping its other components.
 */
public class EmptyBottleFluidStorage implements IFluidHandlerItem, InsertionSupport {

    private static final int BOTTLE_AMOUNT = FluidLevels.toAmount(1);

    private ItemStack container;

    public EmptyBottleFluidStorage(ItemStack container) {
        this.container = container;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !this.container.is(Items.GLASS_BOTTLE)) {
            return 0;
        }
        Holder<Potion> potion;
        if (resource.is(Fluids.WATER)) {
            potion = Potions.WATER;
        } else if (resource.is(FluidInit.PURIFIED_WATER)) {
            potion = ItemInit.PURIFIED_WATER;
        } else {
            return 0;
        }
        if (FluidLevels.toLevels(resource.getAmount()) < 1) {
            return 0;
        }
        if (action.execute()) {
            ItemStack newStack = this.container.transmuteCopy(Items.POTION, 1);
            newStack.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
            this.container = newStack;
        }
        return BOTTLE_AMOUNT;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        // Insertion only
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        // Insertion only
        return FluidStack.EMPTY;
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
        return FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return BOTTLE_AMOUNT;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }

    /** Fabric: EmptyItemFluidStorage (insertion only) */
    @Override
    public boolean supportsInsertion() {
        return true;
    }
}
