package net.dehydration.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.dehydration.DehydrationMain;
import net.dehydration.init.ItemInit;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.Item;

@Mixin(CauldronInteraction.class)
public interface CauldronBehaviorMixin {

    @Inject(method = "addDefaultInteractions", at = @At("TAIL"))
    private static void registerBucketBehaviorMixin(Map<Item, CauldronInteraction> behavior, CallbackInfo info) {
        // Port: on NeoForge the vanilla calls happen in Bootstrap.bootStrap(), before the mod's items exist (touching ItemInit
        // there would register into frozen registries). The four vanilla maps get this entry in DehydrationMain.onCommonSetup;
        // calls made after registration (e.g. by other mods for their own cauldron maps) are handled here as on Fabric.
        if (!DehydrationMain.isContentRegistered()) {
            return;
        }
        behavior.put(ItemInit.PURIFIED_BUCKET, CauldronInteraction.FILL_WATER);
    }
}
