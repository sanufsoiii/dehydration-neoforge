package net.dehydration.fluid.storage;

import net.dehydration.init.BlockInit;
import net.dehydration.init.FluidInit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fabric: {@code SnapshotParticipant<BlockState> implements SingleSlotStorage<FluidVariant>}. NeoForge has no
 * transactions: SIMULATE only computes, EXECUTE changes the block state right away with {@code setBlockAndUpdate}
 * (the Fabric version set the final state with {@code setBlockAndUpdate} in {@code onFinalCommit}).
 * Amounts: one level = one bottle, see {@link FluidLevels}.
 */
public class RainwaterCollectorFluidStorage implements IFluidHandler {

    private final Level world;
    private final BlockPos pos;

    public RainwaterCollectorFluidStorage(Level world, BlockPos pos) {
        this.world = world;
        this.pos = pos;
    }

    private BlockState createSnapshot() {
        return world.getBlockState(pos);
    }

    private RainwaterCollectorFluidContent getCurrentContent() {
        return new RainwaterCollectorFluidContent(createSnapshot().getBlock());
    }

    private void updateLevel(RainwaterCollectorFluidContent newContent, int level, FluidAction action) {
        if (action.simulate()) {
            return;
        }
        BlockState newState = newContent.block.defaultBlockState();

        if (newContent.levelProperty != null) {
            newState = newState.setValue(newContent.levelProperty, level);
        }

        world.setBlockAndUpdate(pos, newState);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return 0;
        }

        if (!resource.is(Fluids.WATER) && !resource.is(FluidInit.PURIFIED_WATER)) {
            return 0;
        }

        RainwaterCollectorFluidContent insertContent = new RainwaterCollectorFluidContent(resource.getFluid());

        int maxLevelsInserted = FluidLevels.toLevels(resource.getAmount());

        if (getAmount() == 0) {
            int levelsInserted = Math.min(maxLevelsInserted, insertContent.maxLevel);

            if (levelsInserted > 0) {
                updateLevel(insertContent, levelsInserted, action);
            }

            return FluidLevels.toAmount(levelsInserted);
        }

        RainwaterCollectorFluidContent currentContent = getCurrentContent();
        RainwaterCollectorFluidContent mixedContent;

        if (resource.is(currentContent.fluid)) {
            mixedContent = currentContent;
        } else if (resource.is(Fluids.WATER) || resource.is(FluidInit.PURIFIED_WATER)) {
            mixedContent = new RainwaterCollectorFluidContent(Fluids.WATER);
        } else {
            return 0;
        }

        int currentLevel = currentContent.currentLevel(createSnapshot());
        int levelsInserted = Math.min(maxLevelsInserted, currentContent.maxLevel - currentLevel);

        if (levelsInserted > 0) {
            updateLevel(mixedContent, currentLevel + levelsInserted, action);
        }

        return FluidLevels.toAmount(levelsInserted);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }

        RainwaterCollectorFluidContent currentContent = getCurrentContent();

        if (resource.is(currentContent.fluid)) {
            return extractLevels(currentContent, FluidLevels.toLevels(resource.getAmount()), action);
        }

        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        RainwaterCollectorFluidContent currentContent = getCurrentContent();
        if (currentContent.fluid == Fluids.EMPTY) {
            return FluidStack.EMPTY;
        }
        return extractLevels(currentContent, FluidLevels.toLevels(maxDrain), action);
    }

    private FluidStack extractLevels(RainwaterCollectorFluidContent currentContent, int maxLevelsExtracted, FluidAction action) {
        int currentLevel = currentContent.currentLevel(createSnapshot());
        int levelsExtracted = Math.min(maxLevelsExtracted, currentLevel);

        if (levelsExtracted > 0) {
            if (levelsExtracted == currentLevel) {
                if (action.execute()) {
                    world.setBlockAndUpdate(pos, BlockInit.RAINWATER_COLLECTOR_BLOCK.defaultBlockState());
                }
            } else {
                updateLevel(currentContent, currentLevel - levelsExtracted, action);
            }
            return new FluidStack(currentContent.fluid, FluidLevels.toAmount(levelsExtracted));
        }

        return FluidStack.EMPTY;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        RainwaterCollectorFluidContent currentContent = getCurrentContent();
        int amount = getAmount();
        return amount > 0 ? new FluidStack(currentContent.fluid, amount) : FluidStack.EMPTY;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }

    public int getAmount() {
        RainwaterCollectorFluidContent currentContent = getCurrentContent();
        return FluidLevels.toAmount(currentContent.currentLevel(createSnapshot()));
    }

    @Override
    public int getTankCapacity(int tank) {
        RainwaterCollectorFluidContent currentContent = getCurrentContent();
        return currentContent.capacity;
    }

    @Override
    public String toString() {
        return "RainwaterCollectorStorage[" + world + ", " + pos + "]";
    }

    private static class RainwaterCollectorFluidContent {

        final Block block;
        final Fluid fluid;
        final int capacity;
        final int maxLevel;
        final IntegerProperty levelProperty;

        private RainwaterCollectorFluidContent(Block block) {
            if (block == BlockInit.RAINWATER_WATER_COLLECTOR_BLOCK) {
                this.block = block;
                fluid = Fluids.WATER;
                maxLevel = 3;
                capacity = FluidLevels.toAmount(maxLevel);
                levelProperty = LayeredCauldronBlock.LEVEL;
            } else if (block == BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK) {
                this.block = block;
                fluid = FluidInit.PURIFIED_WATER;
                maxLevel = 3;
                capacity = FluidLevels.toAmount(maxLevel);
                levelProperty = LayeredCauldronBlock.LEVEL;
            } else {
                this.block = BlockInit.RAINWATER_COLLECTOR_BLOCK;
                fluid = Fluids.EMPTY;
                maxLevel = 1;
                capacity = FluidLevels.BUCKET;
                levelProperty = null;
            }
        }

        private RainwaterCollectorFluidContent(Fluid fluid) {
            if (fluid == Fluids.WATER) {
                this.fluid = fluid;
                block = BlockInit.RAINWATER_WATER_COLLECTOR_BLOCK;
                maxLevel = 3;
                capacity = FluidLevels.toAmount(maxLevel);
                levelProperty = LayeredCauldronBlock.LEVEL;
            } else if (fluid == FluidInit.PURIFIED_WATER) {
                this.fluid = fluid;
                block = BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK;
                maxLevel = 3;
                capacity = FluidLevels.toAmount(maxLevel);
                levelProperty = LayeredCauldronBlock.LEVEL;
            } else {
                this.fluid = Fluids.EMPTY;
                block = BlockInit.RAINWATER_COLLECTOR_BLOCK;
                maxLevel = 1;
                capacity = FluidLevels.BUCKET;
                levelProperty = null;
            }
        }

        private int currentLevel(BlockState state) {
            if (fluid == Fluids.EMPTY) {
                return 0;
            } else if (levelProperty == null) {
                return 1;
            } else {
                return state.getValue(levelProperty);
            }
        }

    }
}
