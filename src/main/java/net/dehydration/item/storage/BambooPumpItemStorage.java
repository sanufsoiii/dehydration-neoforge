package net.dehydration.item.storage;

import net.dehydration.block.entity.BambooPumpEntity;
import net.dehydration.fluid.storage.FluidLevels;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Fabric: {@code SingleStackStorage} over slot 0 of the pump, capacity 1, only items with a fluid storage.
 * NeoForge: a one-slot {@link IItemHandlerModifiable} with the same rules.
 */
public class BambooPumpItemStorage implements IItemHandlerModifiable {

    private final BambooPumpEntity pumpEntity;

    public BambooPumpItemStorage(BambooPumpEntity pumpEntity) {
        this.pumpEntity = pumpEntity;
    }

    protected int getCapacity(ItemStack stack) {
        return 1;
    }

    protected ItemStack getStack() {
        return pumpEntity.getItem(0);
    }

    protected void setStack(ItemStack stack) {
        pumpEntity.setItem(0, stack);
    }

    protected boolean canInsert(ItemStack stack) {
        // only items with a fluid storage are allowed
        return FluidLevels.getItemStorage(stack) != null;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return getStack();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !canInsert(stack)) {
            return stack;
        }
        ItemStack current = getStack();
        int inserted;
        if (current.isEmpty()) {
            inserted = Math.min(stack.getCount(), Math.min(getCapacity(stack), stack.getMaxStackSize()));
        } else if (ItemStack.isSameItemSameComponents(current, stack)) {
            inserted = Math.min(stack.getCount(), Math.min(getCapacity(stack), stack.getMaxStackSize()) - current.getCount());
        } else {
            return stack;
        }
        if (inserted <= 0) {
            return stack;
        }
        if (!simulate) {
            setStack(stack.copyWithCount(current.getCount() + inserted));
        }
        return stack.getCount() > inserted ? stack.copyWithCount(stack.getCount() - inserted) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack current = getStack();
        if (amount <= 0 || current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int extracted = Math.min(amount, current.getCount());
        ItemStack result = current.copyWithCount(extracted);
        if (!simulate) {
            int remaining = current.getCount() - extracted;
            setStack(remaining > 0 ? current.copyWithCount(remaining) : ItemStack.EMPTY);
        }
        return result;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return canInsert(stack);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        setStack(stack);
    }

}
