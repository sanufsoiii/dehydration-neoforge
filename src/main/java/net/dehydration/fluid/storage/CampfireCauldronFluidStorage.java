package net.dehydration.fluid.storage;

import net.dehydration.block.CampfireCauldronBlock;
import net.dehydration.block.entity.CampfireCauldronEntity;
import net.dehydration.init.FluidInit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fabric: {@code SingleVariantStorage<FluidVariant>} whose final commit called {@code setLevel} and, after an
 * insertion that was not purified water into purified water, {@code onFillingCauldron()}. NeoForge has no
 * transactions: the content is read from the block (level) and the block entity (boiled = purified) on every call,
 * SIMULATE only computes, EXECUTE applies the same changes at once. One level = one bottle, see {@link FluidLevels}.
 */
public class CampfireCauldronFluidStorage implements IFluidHandler {

    private static final int MAX_LEVEL = 4;

    private final Level world;
    private final BlockPos pos;
    private final BlockState state;
    private final CampfireCauldronEntity campfireCauldronEntity;
    private boolean updateBoiling = false;

    public CampfireCauldronFluidStorage(Level world, BlockPos pos, BlockState state, CampfireCauldronEntity campfireCauldronEntity) {
        this.world = world;
        this.pos = pos;
        this.state = state;
        this.campfireCauldronEntity = campfireCauldronEntity;
    }

    private BlockState currentState() {
        BlockState current = this.world.getBlockState(this.pos);
        return current.getBlock() instanceof CampfireCauldronBlock ? current : this.state;
    }

    private int fluidLevel() {
        return currentState().getValue(CampfireCauldronBlock.LEVEL);
    }

    /** The stored fluid, {@link Fluids#EMPTY} when the cauldron is empty. */
    private Fluid variant() {
        if (fluidLevel() <= 0) {
            return Fluids.EMPTY;
        }
        return this.campfireCauldronEntity.isBoiled ? FluidInit.PURIFIED_WATER : Fluids.WATER;
    }

    protected boolean canExtract(Fluid fluid) {
        return variant() == fluid && fluidLevel() > 0;
    }

    protected boolean canInsert(Fluid fluid) {
        return (fluid == Fluids.WATER || fluid == FluidInit.PURIFIED_WATER) && fluidLevel() < MAX_LEVEL;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !canInsert(resource.getFluid())) {
            return 0;
        }
        int fluidLevel = fluidLevel();
        int levelIncrease = Math.min(FluidLevels.toLevels(resource.getAmount()), MAX_LEVEL - fluidLevel);
        if (levelIncrease <= 0) {
            return 0;
        }
        if (action.execute()) {
            if (variant() != FluidInit.PURIFIED_WATER || resource.getFluid() != FluidInit.PURIFIED_WATER) {
                this.updateBoiling = true;
            }
            onFinalCommit(fluidLevel + levelIncrease);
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
        int fluidLevel = fluidLevel();
        int levelDecrease = Math.min(maxLevels, fluidLevel);
        if (levelDecrease <= 0) {
            return FluidStack.EMPTY;
        }
        if (action.simulate()) {
            // Mirrors Fabric's aborted test transaction -> readSnapshot setting updateBoiling for unboiled water.
            this.updateBoiling = variant() != FluidInit.PURIFIED_WATER;
        } else if (action.execute()) {
            onFinalCommit(fluidLevel - levelDecrease);
        }
        return new FluidStack(extracted, FluidLevels.toAmount(levelDecrease));
    }

    private void onFinalCommit(int fluidLevel) {
        BlockState currentState = currentState();
        if (currentState.getBlock() instanceof CampfireCauldronBlock campfireCauldronBlock) {
            campfireCauldronBlock.setLevel(this.world, this.pos, currentState, fluidLevel);
            if (this.updateBoiling) {
                this.campfireCauldronEntity.onFillingCauldron();
            }
        }
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        Fluid variant = variant();
        return variant == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(variant, FluidLevels.toAmount(fluidLevel()));
    }

    @Override
    public int getTankCapacity(int tank) {
        return FluidLevels.toAmount(MAX_LEVEL);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(FluidInit.PURIFIED_WATER);
    }
}
