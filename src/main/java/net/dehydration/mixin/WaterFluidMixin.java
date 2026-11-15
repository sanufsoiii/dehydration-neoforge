package net.dehydration.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.dehydration.init.FluidInit;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.WaterFluid;
import net.neoforged.fml.loading.LoadingModList;

@Mixin(WaterFluid.class)
public abstract class WaterFluidMixin {

    // Fabric: FabricLoader.isModLoaded("create"). This initializer runs in WaterFluid's static initializer, which on NeoForge
    // happens in Bootstrap.bootStrap() before ModList exists, so the loading mod list is asked instead.
    @Unique
    private static final boolean isCreateLoaded = LoadingModList.get().getModFileById("create") != null;

    @Inject(method = "isSame", at = @At("HEAD"), cancellable = true)
    private void matchesTypeMixin(Fluid fluid, CallbackInfoReturnable<Boolean> info) {
        if (!isCreateLoaded && (fluid == FluidInit.PURIFIED_WATER || fluid == FluidInit.PURIFIED_FLOWING_WATER)) {
            info.setReturnValue(true);
        }
    }
}
