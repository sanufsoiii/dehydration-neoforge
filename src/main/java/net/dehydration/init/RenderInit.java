package net.dehydration.init;

import net.dehydration.DehydrationMain;
import net.dehydration.block.CampfireCauldronBlock;
import net.dehydration.block.entity.CampfireCauldronEntity;
import net.dehydration.block.render.BambooPumpRenderer;
import net.dehydration.misc.ThirstTooltipComponent;
import net.dehydration.misc.ThirstTooltipData;
import net.dehydration.thirst.ThirstHudRender;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public class RenderInit {

    public static final ResourceLocation THIRST_ICON = DehydrationMain.identifierOf("textures/gui/thirst.png");
    public static final ResourceLocation THIRST_LAYER = DehydrationMain.identifierOf("thirst");

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterColorHandlersEvent.Block.class, RenderInit::registerBlockColors);
        modBus.addListener(FMLClientSetupEvent.class, RenderInit::onClientSetup);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, RenderInit::registerRenderers);
        modBus.addListener(RegisterClientTooltipComponentFactoriesEvent.class, RenderInit::registerTooltipComponents);
        modBus.addListener(RegisterGuiLayersEvent.class, RenderInit::registerGuiLayers);
    }

    // Fabric: ColorProviderRegistry.BLOCK
    private static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(
                (state, world, pos, tintIndex) -> world != null && world.getBlockEntity(pos) != null ? isPurifiedWater(world, pos, state) ? 3708358 : BiomeColors.getAverageWaterColor(world, pos) : 3708358,
                BlockInit.CAMPFIRE_CAULDRON_BLOCK);
        event.register((state, world, pos, tintIndex) -> BiomeColors.getAverageWaterColor(world, pos), BlockInit.COPPER_WATER_CAULDRON_BLOCK);
        event.register((state, world, pos, tintIndex) -> 3708358, BlockInit.COPPER_PURIFIED_WATER_CAULDRON_BLOCK);
        event.register((state, world, pos, tintIndex) -> BiomeColors.getAverageWaterColor(world, pos), BlockInit.RAINWATER_WATER_COLLECTOR_BLOCK);
        event.register((state, world, pos, tintIndex) -> 3708358, BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK);
    }

    @SuppressWarnings("deprecation")
    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // Fabric: BlockRenderLayerMap.INSTANCE.putBlock(...). The block models come from the original jar and have no
            // "render_type", so the layers are set here as on Fabric.
            ItemBlockRenderTypes.setRenderLayer(BlockInit.CAMPFIRE_CAULDRON_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.COPPER_CAULDRON_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.COPPER_WATER_CAULDRON_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.COPPER_POWDERED_CAULDRON_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.COPPER_PURIFIED_WATER_CAULDRON_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.BAMBOO_PUMP_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.RAINWATER_COLLECTOR_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.RAINWATER_WATER_COLLECTOR_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.RAINWATER_POWDERED_COLLECTOR_BLOCK, RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK, RenderType.cutout());

            // Fabric: BlockRenderLayerMap.INSTANCE.putFluids(RenderType.translucent(), ...)
            ItemBlockRenderTypes.setRenderLayer(FluidInit.PURIFIED_WATER, RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(FluidInit.PURIFIED_FLOWING_WATER, RenderType.translucent());
        });

        // Fabric: FluidRenderHandlerRegistry.INSTANCE.register(PURIFIED_WATER / PURIFIED_FLOWING_WATER, SimpleFluidRenderHandler.coloredWater(3708358)).
        // The purified water fluids use NeoForge's water FluidType (see PurifiedWaterFluid#getFluidType), so they render
        // with the water textures; the fixed tint is applied by mixin.client.LiquidBlockRendererMixin.
        // Fabric: FluidRenderHandlerRegistry.INSTANCE.setBlockTransparency(BlockInit.PURIFIED_WATER, true) -> the purified
        // water block overrides shouldDisplayFluidOverlay (BlockInit).
    }

    // Fabric: BlockEntityRendererFactories.register(BlockInit.BAMBOO_PUMP_ENTITY, BambooPumpRenderer::new)
    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BlockInit.BAMBOO_PUMP_ENTITY, BambooPumpRenderer::new);
    }

    // Fabric: TooltipComponentCallback.EVENT
    private static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ThirstTooltipData.class, ThirstTooltipComponent::new);
    }

    // Fabric: mixin.client.InGameHudMixin drew the thirst bar at the tail of Gui.renderFood and added one heart row to
    // Gui.getVisibleVehicleHeartRows so that the air bubbles moved up. On NeoForge the HUD is split into layers and the
    // air layer is placed by Gui.rightHeight, so the thirst bar is its own layer right after the food layer.
    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, THIRST_LAYER, RenderInit::renderThirstLayer);
    }

    private static void renderThirstLayer(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        // The vanilla food layer only renders inside the group condition canHurtPlayer() and while the GUI is shown;
        // modded layers do not inherit those conditions.
        if (client.options.hideGui || client.gameMode == null || !client.gameMode.canHurtPlayer()) {
            return;
        }
        // Gui#getCameraPlayer() (private)
        Player player = client.getCameraEntity() instanceof Player cameraPlayer ? cameraPlayer : null;
        if (player == null) {
            return;
        }
        client.getProfiler().push("dehydration_thirst");
        ThirstHudRender.renderThirstHud(guiGraphics, client, player, guiGraphics.guiWidth(), guiGraphics.guiHeight(), client.gui.getGuiTicks());
        if (ThirstHudRender.shouldRenderThirstHud(player)) {
            client.gui.rightHeight += 10;
        }
        client.getProfiler().pop();
    }

    private static boolean isPurifiedWater(BlockAndTintGetter blockRenderView, BlockPos blockPos, BlockState state) {
        if (blockRenderView.getBlockEntity(blockPos) != null && blockRenderView.getBlockEntity(blockPos) instanceof CampfireCauldronEntity) {
            return ((CampfireCauldronBlock) state.getBlock()).isPurifiedWater(blockRenderView.getBlockEntity(blockPos).getLevel(), blockPos);
        }
        return false;

    }

}
