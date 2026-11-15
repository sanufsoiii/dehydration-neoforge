package net.dehydration.port.smoke;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import net.dehydration.DehydrationMain;
import net.dehydration.access.ThirstManagerAccess;
import net.dehydration.block.CampfireCauldronBlock;
import net.dehydration.block.entity.BambooPumpEntity;
import net.dehydration.block.entity.CampfireCauldronEntity;
import net.dehydration.init.BlockInit;
import net.dehydration.init.EffectInit;
import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.dehydration.init.SoundInit;
import net.dehydration.init.TagInit;
import net.dehydration.item.component.FlaskComponent;
import net.dehydration.thirst.ThirstManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Port self-check for the dedicated server, enabled only by {@code -Ddehydration.port.serverSmoke=true} (run config
 * serverSmoke). After the world is created it spawns one instance of every entity type of the mod (Dehydration has
 * none), places every block of the mod, runs the ported fluid/item storages and the data hooks once, ticks the server
 * for 100 ticks, checks the placed blocks again and stops the server.
 */
public final class ServerSmoke {

    private static final Logger LOGGER = LoggerFactory.getLogger("dehydration");
    private static final int TICKS = 100;

    private static int ticks = -1;
    private static int entityCount = 0;
    private static final List<BlockPos> PLACED = new ArrayList<>();
    private static final List<String> FAILURES = new ArrayList<>();
    private static int checks = 0;
    private static BlockPos campfireCauldronPos;
    private static BlockPos pumpPos;
    private static BlockPos purifiedWaterPos;

    private ServerSmoke() {
    }

    public static void register(IEventBus gameBus) {
        LOGGER.info("[dehydration-port] SERVER_SMOKE_ENABLED");
        gameBus.addListener(ServerStartedEvent.class, ServerSmoke::onServerStarted);
        gameBus.addListener(ServerTickEvent.Post.class, ServerSmoke::onServerTick);
    }

    private static void check(String name, Supplier<Object> detail, boolean ok) {
        checks++;
        if (ok) {
            LOGGER.info("[dehydration-port] SMOKE_CHECK ok {} ({})", name, detail.get());
        } else {
            FAILURES.add(name);
            LOGGER.warn("[dehydration-port] SMOKE_CHECK FAILED {} ({})", name, detail.get());
        }
    }

    private static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();

        // 1. One instance of every EntityType of the mod
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                continue;
            }
            Entity entity = type.create(level, null, spawn.above(2), MobSpawnType.COMMAND, false, false);
            if (entity == null) {
                FAILURES.add("entity " + id);
                LOGGER.warn("[dehydration-port] SMOKE_CHECK FAILED entity {} could not be created", id);
                continue;
            }
            level.addFreshEntity(entity);
            entityCount++;
            LOGGER.info("[dehydration-port] SMOKE_SPAWNED {}", id);
        }
        LOGGER.info("[dehydration-port] SMOKE_ENTITY_TYPES {}", entityCount);

        // 2. Every block of the mod on a stone platform above the spawn point (spawn chunks stay loaded)
        int baseY = Math.min(level.getMaxBuildHeight() - 10, Math.max(spawn.getY(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ())) + 20);
        BlockPos origin = new BlockPos(spawn.getX() - 14, baseY, spawn.getZ());
        for (int x = -1; x <= 29; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 2; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        int index = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                continue;
            }
            BlockPos pos = origin.offset(index * 2, 0, 0);
            index++;
            if (block == BlockInit.CAMPFIRE_CAULDRON_BLOCK) {
                level.setBlockAndUpdate(pos.below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
                campfireCauldronPos = pos;
            } else if (block == BlockInit.PURIFIED_WATER) {
                // a basin, so the source stays where it is
                level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
                purifiedWaterPos = pos;
            } else if (block == BlockInit.BAMBOO_PUMP_BLOCK) {
                pumpPos = pos;
            }
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            PLACED.add(pos);
            check("place " + id, () -> level.getBlockState(pos).getBlock(), level.getBlockState(pos).is(block));
        }

        runStorageChecks(level, origin.offset(0, 0, 2));
        runRegistrationChecks(server);
        runDataChecks(server, level);
        runPlayerEventChecks(level);

        ticks = 0;
    }

    private static IFluidHandler blockFluidHandler(ServerLevel level, BlockPos pos) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
    }

    /** The ported Fabric Transfer API storages (fluid capabilities, item capability of the pump), with real blocks. */
    private static void runStorageChecks(ServerLevel level, BlockPos row) {
        // Copper cauldron: a water bucket fills all three levels
        BlockPos copper = row;
        level.setBlockAndUpdate(copper, BlockInit.COPPER_CAULDRON_BLOCK.defaultBlockState());
        FluidActionResult bucketIntoCopper = FluidUtil.tryEmptyContainer(new ItemStack(Items.WATER_BUCKET), blockFluidHandler(level, copper), Integer.MAX_VALUE, null, true);
        check("water bucket -> copper cauldron", () -> bucketIntoCopper.getResult() + " " + level.getBlockState(copper),
                bucketIntoCopper.isSuccess() && bucketIntoCopper.getResult().is(Items.BUCKET) && level.getBlockState(copper).is(BlockInit.COPPER_WATER_CAULDRON_BLOCK)
                        && level.getBlockState(copper).getValue(LayeredCauldronBlock.LEVEL) == 3);

        // Leather flask (2 levels) takes two levels of water from the copper cauldron, as dirty water
        FluidActionResult flaskFromCopper = FluidUtil.tryFillContainer(new ItemStack(ItemInit.LEATHER_FLASK), blockFluidHandler(level, copper), Integer.MAX_VALUE, null, true);
        FlaskComponent flaskData = flaskFromCopper.isSuccess() ? flaskFromCopper.getResult().get(ItemInit.FLASK_DATA) : null;
        check("copper cauldron -> leather flask", () -> flaskData + " " + level.getBlockState(copper),
                flaskData != null && flaskData.fillLevel() == 2 && flaskData.qualityLevel() == 2 && level.getBlockState(copper).getValue(LayeredCauldronBlock.LEVEL) == 1);

        // A partly filled cauldron does not take a full bucket (whole buckets only, as on Fabric)
        FluidActionResult bucketIntoPartial = FluidUtil.tryEmptyContainer(new ItemStack(Items.WATER_BUCKET), blockFluidHandler(level, copper), Integer.MAX_VALUE, null, true);
        check("water bucket -> partly filled copper cauldron is refused", () -> level.getBlockState(copper), !bucketIntoPartial.isSuccess());

        // Glass bottle from a purified water copper cauldron -> purified water bottle
        level.setBlockAndUpdate(copper, BlockInit.COPPER_PURIFIED_WATER_CAULDRON_BLOCK.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        FluidActionResult bottleFromPurified = FluidUtil.tryFillContainer(new ItemStack(Items.GLASS_BOTTLE), blockFluidHandler(level, copper), Integer.MAX_VALUE, null, true);
        check("purified copper cauldron -> glass bottle", () -> bottleFromPurified.getResult() + " " + level.getBlockState(copper),
                bottleFromPurified.isSuccess() && bottleFromPurified.getResult().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(ItemInit.PURIFIED_WATER)
                        && level.getBlockState(copper).getValue(LayeredCauldronBlock.LEVEL) == 2);

        // Water bottle into the same cauldron mixes to water
        ItemStack waterBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        FluidActionResult waterBottleIntoPurified = FluidUtil.tryEmptyContainer(waterBottle, blockFluidHandler(level, copper), Integer.MAX_VALUE, null, true);
        check("water bottle -> purified copper cauldron mixes to water", () -> waterBottleIntoPurified.getResult() + " " + level.getBlockState(copper),
                waterBottleIntoPurified.isSuccess() && waterBottleIntoPurified.getResult().is(Items.GLASS_BOTTLE) && level.getBlockState(copper).is(BlockInit.COPPER_WATER_CAULDRON_BLOCK)
                        && level.getBlockState(copper).getValue(LayeredCauldronBlock.LEVEL) == 3);

        // Rainwater collector: purified water bucket in, a bowl takes two levels out
        BlockPos collector = row.offset(2, 0, 0);
        level.setBlockAndUpdate(collector, BlockInit.RAINWATER_COLLECTOR_BLOCK.defaultBlockState());
        FluidActionResult purifiedBucketIntoCollector = FluidUtil.tryEmptyContainer(new ItemStack(ItemInit.PURIFIED_BUCKET), blockFluidHandler(level, collector), Integer.MAX_VALUE, null, true);
        FluidActionResult bowlFromCollector = FluidUtil.tryFillContainer(new ItemStack(Items.BOWL), blockFluidHandler(level, collector), Integer.MAX_VALUE, null, true);
        check("purified bucket -> rainwater collector -> bowl", () -> purifiedBucketIntoCollector.getResult() + " " + bowlFromCollector.getResult() + " " + level.getBlockState(collector),
                purifiedBucketIntoCollector.isSuccess() && bowlFromCollector.isSuccess() && bowlFromCollector.getResult().is(ItemInit.PURIFIED_WATER_BOWL)
                        && level.getBlockState(collector).is(BlockInit.RAINWATER_PURIFIED_WATER_COLLECTOR_BLOCK)
                        && level.getBlockState(collector).getValue(LayeredCauldronBlock.LEVEL) == 1);

        // Campfire cauldron: a purified water bowl gives two levels and resets boiling
        if (campfireCauldronPos != null) {
            FluidActionResult bowlIntoCampfire = FluidUtil.tryEmptyContainer(new ItemStack(ItemInit.PURIFIED_WATER_BOWL), blockFluidHandler(level, campfireCauldronPos), Integer.MAX_VALUE, null,
                    true);
            check("purified water bowl -> campfire cauldron", () -> bowlIntoCampfire.getResult() + " " + level.getBlockState(campfireCauldronPos),
                    bowlIntoCampfire.isSuccess() && bowlIntoCampfire.getResult().is(Items.BOWL) && level.getBlockState(campfireCauldronPos).getValue(CampfireCauldronBlock.LEVEL) == 2
                            && level.getBlockEntity(campfireCauldronPos) instanceof CampfireCauldronEntity entity && !entity.isBoiled);
        }

        // Bamboo pump: item capability takes an empty bucket, two pumps make a purified water bucket
        if (pumpPos != null && level.getBlockEntity(pumpPos) instanceof BambooPumpEntity pump) {
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pumpPos, null);
            ItemStack rest = items == null ? ItemStack.EMPTY : items.insertItem(0, new ItemStack(Items.BUCKET, 4), false);
            boolean inserted = items != null && rest.getCount() == 3 && pump.getItem(0).is(Items.BUCKET);
            ItemStack refused = items == null ? ItemStack.EMPTY : items.insertItem(0, new ItemStack(Items.STONE), true);
            pump.increasePumpCount(1);
            boolean notYet = pump.getItem(0).is(Items.BUCKET);
            pump.increasePumpCount(1);
            check("bamboo pump: bucket in through the item capability, filled after two pumps", () -> pump.getItem(0) + " rest=" + rest + " refused=" + refused,
                    inserted && refused.is(Items.STONE) && notYet && pump.getItem(0).is(ItemInit.PURIFIED_BUCKET));
            if (items != null) {
                items.extractItem(0, 1, false);
            }
        } else {
            check("bamboo pump block entity", () -> pumpPos, false);
        }

        // Bowl capacity: a bowl does not take a single level
        FluidStack oneLevel = new FluidStack(Fluids.WATER, 333);
        IFluidHandler bowl = new ItemStack(Items.BOWL).getCapability(Capabilities.FluidHandler.ITEM);
        check("bowl refuses one level", () -> bowl, bowl != null && bowl.fill(oneLevel, IFluidHandler.FluidAction.SIMULATE) == 0
                && bowl.fill(new FluidStack(Fluids.WATER, 666), IFluidHandler.FluidAction.SIMULATE) == 666);
    }

    /** Every registration of the Fabric original must still exist under the same id. Client-only registrations are
     *  covered by the client smoke (renderers, HUD layer, tooltips, config screen). */
    private static void runRegistrationChecks(MinecraftServer server) {
        int blocks = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (DehydrationMain.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace())) {
                blocks++;
            }
        }
        int items = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (DehydrationMain.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
                items++;
            }
        }
        int entityTypes = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (DehydrationMain.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace())) {
                entityTypes++;
            }
        }
        int fluids = 0;
        int blockEntities = 0;
        for (ResourceLocation id : BuiltInRegistries.FLUID.keySet()) {
            if (DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                fluids++;
            }
        }
        for (ResourceLocation id : BuiltInRegistries.BLOCK_ENTITY_TYPE.keySet()) {
            if (DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                blockEntities++;
            }
        }
        int effects = 0;
        for (ResourceLocation id : BuiltInRegistries.MOB_EFFECT.keySet()) {
            if (DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                effects++;
            }
        }
        int sounds = 0;
        for (ResourceLocation id : BuiltInRegistries.SOUND_EVENT.keySet()) {
            if (DehydrationMain.MOD_ID.equals(id.getNamespace())) {
                sounds++;
            }
        }

        String[] blockIds = { "campfire_cauldron", "copper_cauldron", "water_copper_cauldron", "powder_snow_copper_cauldron", "purified_water_copper_cauldron",
                "bamboo_pump", "purified_water", "rainwater_collector", "water_rainwater_collector", "powder_snow_rainwater_collector",
                "purified_water_rainwater_collector" };
        String[] itemIds = { "leather_flask", "iron_leather_flask", "golden_leather_flask", "diamond_leather_flask", "netherite_leather_flask", "handbook",
                "purified_water_bucket", "water_bowl", "purified_water_bowl", "campfire_cauldron", "copper_cauldron", "bamboo_pump", "rainwater_collector" };
        boolean allBlocks = true;
        for (String id : blockIds) {
            allBlocks &= BuiltInRegistries.BLOCK.containsKey(DehydrationMain.identifierOf(id));
        }
        boolean allItems = true;
        for (String id : itemIds) {
            allItems &= BuiltInRegistries.ITEM.containsKey(DehydrationMain.identifierOf(id));
        }

        int blockCount = blocks;
        int itemCount = items;
        int entityTypeCount = entityTypes;
        int fluidCount = fluids;
        int blockEntityCount = blockEntities;
        int effectCount = effects;
        int soundCount = sounds;
        boolean blocksOk = allBlocks;
        boolean itemsOk = allItems;
        check("block registrations", () -> blockCount + " " + blocksOk, blockCount == blockIds.length && blocksOk);
        check("item registrations", () -> itemCount + " " + itemsOk, itemCount == itemIds.length && itemsOk);
        check("entity type registrations (none in the original)", () -> entityTypeCount, entityTypeCount == 0);
        check("fluid registrations", () -> fluidCount, fluidCount == 2);
        check("block entity type registrations", () -> blockEntityCount, blockEntityCount == 2);
        check("effect registrations", () -> effectCount, effectCount == 2);
        check("sound registrations", () -> soundCount, soundCount == 4);
        check("block entity ids", () -> BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(BlockInit.CAMPFIRE_CAULDRON_ENTITY) + " "
                + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(BlockInit.BAMBOO_PUMP_ENTITY),
                DehydrationMain.identifierOf("campfire_cauldron_entity").equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(BlockInit.CAMPFIRE_CAULDRON_ENTITY))
                        && DehydrationMain.identifierOf("bamboo_pump_entity").equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(BlockInit.BAMBOO_PUMP_ENTITY)));
        check("fluid ids", () -> BuiltInRegistries.FLUID.getKey(FluidInit.PURIFIED_WATER) + " " + BuiltInRegistries.FLUID.getKey(FluidInit.PURIFIED_FLOWING_WATER),
                DehydrationMain.identifierOf("purified_water").equals(BuiltInRegistries.FLUID.getKey(FluidInit.PURIFIED_WATER))
                        && DehydrationMain.identifierOf("purified_flowing_water").equals(BuiltInRegistries.FLUID.getKey(FluidInit.PURIFIED_FLOWING_WATER)));
        check("effect ids", () -> BuiltInRegistries.MOB_EFFECT.getKey(EffectInit.THIRST.value()) + " " + BuiltInRegistries.MOB_EFFECT.getKey(EffectInit.HYDRATION.value()),
                DehydrationMain.identifierOf("thirst_effect").equals(BuiltInRegistries.MOB_EFFECT.getKey(EffectInit.THIRST.value()))
                        && DehydrationMain.identifierOf("hydration_effect").equals(BuiltInRegistries.MOB_EFFECT.getKey(EffectInit.HYDRATION.value())));
        check("sound ids", () -> BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.FILL_FLASK_EVENT) + " " + BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.WATER_SIP_EVENT) + " "
                + BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.EMPTY_FLASK_EVENT) + " " + BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.CAULDRON_BUBBLE_EVENT),
                DehydrationMain.identifierOf("fill_flask").equals(BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.FILL_FLASK_EVENT))
                        && DehydrationMain.identifierOf("water_sip").equals(BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.WATER_SIP_EVENT))
                        && DehydrationMain.identifierOf("empty_flask").equals(BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.EMPTY_FLASK_EVENT))
                        && DehydrationMain.identifierOf("cauldron_bubble").equals(BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.CAULDRON_BUBBLE_EVENT)));
        check("potion ids", () -> BuiltInRegistries.POTION.getKey(ItemInit.PURIFIED_WATER.value()) + " " + BuiltInRegistries.POTION.getKey(ItemInit.HYDRATION.value()),
                ResourceLocation.withDefaultNamespace("purified_water").equals(BuiltInRegistries.POTION.getKey(ItemInit.PURIFIED_WATER.value()))
                        && ResourceLocation.withDefaultNamespace("hydration").equals(BuiltInRegistries.POTION.getKey(ItemInit.HYDRATION.value())));
        check("data component ids", () -> BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ItemInit.COOLDOWN) + " " + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ItemInit.FLASK_DATA),
                ResourceLocation.withDefaultNamespace("cooldown").equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ItemInit.COOLDOWN))
                        && ResourceLocation.withDefaultNamespace("fill_level").equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ItemInit.FLASK_DATA)));

        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ItemInit.DEHYDRATION_ITEM_GROUP);
        int tabItems = -1;
        if (tab != null) {
            tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.VANILLA_SET, false, server.registryAccess()));
            tabItems = tab.getDisplayItems().size();
        }
        int tabItemCount = tabItems;
        check("creative tab", () -> tabItemCount, tab != null && DehydrationMain.identifierOf("item_group").equals(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab)) && tabItemCount == itemIds.length);

        Registry<Item> itemRegistry = server.registryAccess().registryOrThrow(Registries.ITEM);
        var fluidRegistry = server.registryAccess().registryOrThrow(Registries.FLUID);
        var blockRegistry = server.registryAccess().registryOrThrow(Registries.BLOCK);
        // The six item tags are data-pack extension points; in the 1.4.2 release all of them are empty (except one
        // optional Croptopia reference), so only their existence is checked. Vanilla hydration values come from
        // data/dehydration/hydration_items and are checked by DataLoader below.
        boolean itemTags = itemRegistry.getTag(TagInit.HYDRATING_FOOD).isPresent()
                && itemRegistry.getTag(TagInit.STRONGER_HYDRATING_FOOD).isPresent()
                && itemRegistry.getTag(TagInit.HYDRATING_STEW).isPresent()
                && itemRegistry.getTag(TagInit.STRONGER_HYDRATING_STEW).isPresent()
                && itemRegistry.getTag(TagInit.HYDRATING_DRINKS).isPresent()
                && itemRegistry.getTag(TagInit.STRONGER_HYDRATING_DRINKS).isPresent();
        check("item hydration tags", () -> itemTags, itemTags);
        check("purified water fluid tag", () -> fluidRegistry.getTag(TagInit.PURIFIED_WATER).map(t -> t.size()).orElse(-1),
                fluidRegistry.getTag(TagInit.PURIFIED_WATER).map(t -> t.size() == 2).orElse(false));
        check("purified water in minecraft:water", () -> fluidRegistry.getTag(FluidTags.WATER).map(t -> t.size()).orElse(-1),
                fluidRegistry.getTag(FluidTags.WATER).map(t -> t.contains(FluidInit.PURIFIED_WATER.builtInRegistryHolder())).orElse(false));
        check("cauldrons block tag", () -> blockRegistry.getTag(BlockTags.CAULDRONS).map(t -> t.size()).orElse(-1),
                blockRegistry.getTag(BlockTags.CAULDRONS).map(t -> t.contains(BlockInit.CAMPFIRE_CAULDRON_BLOCK.builtInRegistryHolder())).orElse(false));
        check("thirst damage type", () -> ThirstManager.THIRST.location(),
                server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(ThirstManager.THIRST).isPresent());

        boolean command = server.getCommands().getDispatcher().getRoot().getChild("thirst") != null;
        check("thirst command", () -> command, command);
        boolean dispenserBehaviors = true;
        for (Item item : ItemInit.FLASK_ITEM_LIST) {
            dispenserBehaviors &= DispenserBlock.DISPENSER_REGISTRY.containsKey(item);
        }
        check("flask dispenser behaviors", () -> ItemInit.FLASK_ITEM_LIST.size(), dispenserBehaviors && ItemInit.FLASK_ITEM_LIST.size() == 5);
    }

    private static void runDataChecks(MinecraftServer server, ServerLevel level) {
        // Recipes (purified_water_bottle uses the neoforge:components ingredient instead of fabric:components)
        long recipes = server.getRecipeManager().getRecipes().stream().filter(holder -> DehydrationMain.MOD_ID.equals(holder.id().getNamespace())).count();
        check("recipes loaded", () -> recipes, recipes == 18 && server.getRecipeManager().byKey(DehydrationMain.identifierOf("purified_water_bottle")).isPresent());

        // Brewing (RegisterBrewingRecipesEvent): all three original mixes
        ItemStack waterPotion = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        ItemStack purifiedWaterPotion = PotionContents.createItemStack(Items.POTION, ItemInit.PURIFIED_WATER);
        boolean brewing = server.potionBrewing().hasMix(waterPotion, new ItemStack(Items.CHARCOAL))
                && server.potionBrewing().hasMix(waterPotion, new ItemStack(Items.KELP))
                && server.potionBrewing().hasMix(purifiedWaterPotion, new ItemStack(Items.GHAST_TEAR));
        check("brewing mixes", () -> brewing, brewing);

        // Cauldron and dispenser behaviors registered in common setup
        check("cauldron behaviors", () -> "", CauldronInteraction.EMPTY.map().containsKey(ItemInit.PURIFIED_BUCKET) && CauldronInteraction.WATER.map().containsKey(ItemInit.WATER_BOWL)
                && CauldronInteraction.WATER.map().containsKey(Items.BOWL));

        // hydration_items data (DataLoader via AddReloadListenerEvent)
        check("hydration templates", () -> DehydrationMain.HYDRATION_TEMPLATES.size(), DehydrationMain.HYDRATION_TEMPLATES.size() == 5);

        // Thirst data on a ServerPlayer (PlayerEntityMixin save/load)
        FakePlayer fakePlayer = FakePlayerFactory.getMinecraft(level);
        ThirstManager thirstManager = ((ThirstManagerAccess) fakePlayer).getThirstManager();
        thirstManager.setThirstLevel(7);
        CompoundTag tag = fakePlayer.saveWithoutId(new CompoundTag());
        ThirstManager loaded = new ThirstManager();
        loaded.readNbt(tag);
        check("thirst NBT round trip", () -> tag.getInt("ThirstLevel") + " " + tag.getBoolean("HasThirst"), tag.contains("ThirstLevel") && loaded.getThirstLevel() == 7);
        thirstManager.setThirstLevel(20);

        // Purified water uses the water FluidType (entity physics like water)
        check("purified water fluid type", () -> FluidInit.PURIFIED_WATER.getFluidType(), FluidInit.PURIFIED_WATER.getFluidType() == Fluids.WATER.getFluidType()
                && FluidInit.PURIFIED_FLOWING_WATER.getFluidType() == Fluids.WATER.getFluidType());
    }

    /** Direct checks of the ported PlayerEvent listeners with two fake players (no client connection needed). */
    private static void runPlayerEventChecks(ServerLevel level) {
        FakePlayer oldPlayer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "dehydration_old"));
        FakePlayer newPlayer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "dehydration_new"));
        ThirstManager oldThirst = ((ThirstManagerAccess) oldPlayer).getThirstManager();
        ThirstManager newThirst = ((ThirstManagerAccess) newPlayer).getThirstManager();

        oldThirst.setThirst(true);
        oldThirst.setThirstLevel(7);
        newThirst.setThirst(true);
        newThirst.setThirstLevel(20);
        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(newPlayer, oldPlayer, false));
        check("clone alive copies thirst", () -> newThirst.getThirstLevel() + " " + newThirst.hasThirst(), newThirst.getThirstLevel() == 7 && newThirst.hasThirst());

        oldThirst.setThirst(true);
        oldThirst.setThirstLevel(7);
        newThirst.setThirst(false);
        newThirst.setThirstLevel(20);
        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(newPlayer, oldPlayer, true));
        check("clone death copies only hasThirst", () -> newThirst.getThirstLevel() + " " + newThirst.hasThirst(), newThirst.getThirstLevel() == 20 && newThirst.hasThirst());

        newThirst.setThirst(true);
        newThirst.setThirstLevel(7);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(newPlayer, Level.OVERWORLD, Level.NETHER));
        int syncedLevel = syncedThirstLevel(newPlayer);
        check("dimension change invalidates the synced level", () -> syncedLevel, syncedLevel == -1);
    }

    /** Mixin-added field; @Unique may prefix it, so search by name. */
    private static int syncedThirstLevel(FakePlayer player) {
        for (Field field : net.minecraft.server.level.ServerPlayer.class.getDeclaredFields()) {
            if (field.getName().contains("syncedThirstLevel") && field.getType() == int.class) {
                try {
                    field.setAccessible(true);
                    return field.getInt(player);
                } catch (ReflectiveOperationException e) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return Integer.MIN_VALUE;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (ticks < 0) {
            return;
        }
        ticks++;
        if (ticks < TICKS) {
            return;
        }
        ticks = -1;
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();

        int present = 0;
        for (BlockPos pos : PLACED) {
            BlockState state = level.getBlockState(pos);
            if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(DehydrationMain.MOD_ID)) {
                present++;
            } else {
                LOGGER.warn("[dehydration-port] SMOKE_CHECK block at {} is now {}", pos, state);
            }
        }
        int placed = PLACED.size();
        int stillPresent = present;
        check("blocks still present after " + TICKS + " ticks", () -> stillPresent + "/" + placed, present == placed);
        if (purifiedWaterPos != null) {
            check("purified water source", () -> level.getFluidState(purifiedWaterPos), level.getFluidState(purifiedWaterPos).is(FluidInit.PURIFIED_WATER));
        }
        if (campfireCauldronPos != null) {
            check("campfire cauldron block entity", () -> level.getBlockEntity(campfireCauldronPos), level.getBlockEntity(campfireCauldronPos) instanceof CampfireCauldronEntity);
        }

        if (FAILURES.isEmpty()) {
            LOGGER.info("[dehydration-port] SERVER_SMOKE_OK entities={} blocks={} checks={} ticks={}", entityCount, placed, checks, TICKS);
        } else {
            LOGGER.error("[dehydration-port] SERVER_SMOKE_FAILED entities={} blocks={} failed={}", entityCount, placed, FAILURES);
        }
        server.halt(false);
    }
}
