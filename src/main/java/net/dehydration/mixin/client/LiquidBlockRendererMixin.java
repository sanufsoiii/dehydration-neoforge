package net.dehydration.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.dehydration.fluid.PurifiedWaterFluid;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Port: replaces Fabric's {@code FluidRenderHandlerRegistry.register(PURIFIED_WATER, SimpleFluidRenderHandler.coloredWater(3708358))}.
 * Purified water uses NeoForge's water FluidType (same physics as water, like the minecraft:water tag gave it on Fabric),
 * whose client extension tints with the biome water color. On Fabric the purified water had the fixed color 3708358.
 */
@Mixin(LiquidBlockRenderer.class)
public abstract class LiquidBlockRendererMixin {

    @ModifyExpressionValue(method = "tesselate", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/extensions/common/IClientFluidTypeExtensions;getTintColor(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int purifiedWaterTintMixin(int original, @Local(argsOnly = true) FluidState fluidState) {
        if (fluidState.getType() instanceof PurifiedWaterFluid) {
            // NeoForge takes the vertex alpha from the top byte of the tint; the vanilla/Fabric renderer always used 1.0.
            return 3708358 | 0xFF000000;
        }
        return original;
    }
}
