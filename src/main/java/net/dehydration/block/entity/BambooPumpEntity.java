package net.dehydration.block.entity;

import net.dehydration.init.BlockInit;
import net.dehydration.init.ConfigInit;
import net.dehydration.init.FluidInit;
import net.dehydration.fluid.storage.FluidLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

public class BambooPumpEntity extends BlockEntity implements Container {

    private final NonNullList<ItemStack> inventory = NonNullList.withSize(1, ItemStack.EMPTY);
    private int pumpCount = 0;
    private int cooldown = 0;

    public BambooPumpEntity(BlockPos pos, BlockState state) {
        super(BlockInit.BAMBOO_PUMP_ENTITY, pos, state);
    }

    @Override
    public void loadAdditional(CompoundTag nbt, Provider registryLookup) {
        super.loadAdditional(nbt, registryLookup);
        this.inventory.clear();
        ContainerHelper.loadAllItems(nbt, inventory, registryLookup);
        this.pumpCount = nbt.getInt("PumpCount");
        this.cooldown = nbt.getInt("Cooldown");
    }

    @Override
    public void saveAdditional(CompoundTag nbt, Provider registryLookup) {
        super.saveAdditional(nbt, registryLookup);
        ContainerHelper.saveAllItems(nbt, inventory, registryLookup);
        nbt.putInt("PumpCount", this.pumpCount);
        nbt.putInt("Cooldown", this.cooldown);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        sendUpdate();
    }

    public static void clientTick(Level world, BlockPos pos, BlockState state, BambooPumpEntity blockEntity) {
        blockEntity.update();
    }

    public static void serverTick(Level world, BlockPos pos, BlockState state, BambooPumpEntity blockEntity) {
        blockEntity.update();
    }

    private void update() {
        if (this.cooldown > 0) {
            this.cooldown--;
            if (this.cooldown == 0 && this.level != null && !this.level.isClientSide()) {
                this.setChanged();
            }
        }
    }

    private void sendUpdate() {
        if (this.level != null) {
            BlockState state = this.level.getBlockState(this.worldPosition);
            (this.level).sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    private void updateInventory() {
        ItemStack itemStack = getItem(0);
        if (!itemStack.isEmpty()) {
            // Fabric: the fluid storage of the item in the pump's own item storage (ContainerItemContext.ofSingleSlot),
            // filled inside a transaction that was committed only if something was inserted.
            IFluidHandlerItem fluidStorage = itemStack.getCapability(Capabilities.FluidHandler.ITEM);
            if (fluidStorage != null && FluidLevels.supportsInsertion(fluidStorage)) {
                int amount = FluidLevels.toAmount(pumpCount * 2);
                try {
                    if (fluidStorage.fill(new FluidStack(FluidInit.PURIFIED_WATER, amount), IFluidHandler.FluidAction.EXECUTE) > 0) {
                        // Fabric: the item slot storage wrote the exchanged stack back with setItem(0, ...)
                        this.setItem(0, fluidStorage.getContainer());
                        pumpCount = 0;
                        cooldown = ConfigInit.CONFIG.pump_cooldown;
                        this.setChanged();
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    @Override
    public void clearContent() {
        this.inventory.clear();
        this.pumpCount = 0;
        this.setChanged();
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return this.getItem(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.inventory.get(0);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.inventory, slot, 1);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.clearContent();
        this.inventory.set(0, stack);
        this.setChanged();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        this.setChanged();
        return ContainerHelper.takeItem(this.inventory, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(Provider registryLookup) {
        return this.saveWithoutMetadata(registryLookup);
    }

    public void increasePumpCount(int count) {
        this.pumpCount += count;
        updateInventory();
        super.setChanged();
    }

    public int getCooldown() {
        return this.cooldown;
    }

    public void setCooldown(int ticks) {
        this.cooldown = ticks;
        this.setChanged();
    }

}
