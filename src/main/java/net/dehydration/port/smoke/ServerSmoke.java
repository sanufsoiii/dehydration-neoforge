package net.dehydration.port.smoke;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.dehydration.DehydrationMain;
import net.dehydration.access.ThirstManagerAccess;
import net.dehydration.block.CampfireCauldronBlock;
import net.dehydration.block.entity.BambooPumpEntity;
import net.dehydration.block.entity.CampfireCauldronEntity;
import net.dehydration.init.BlockInit;
import net.dehydration.init.FluidInit;
import net.dehydration.init.ItemInit;
import net.dehydration.item.component.FlaskComponent;
import net.dehydration.thirst.ThirstManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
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
        runDataChecks(server, level);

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

    private static void runDataChecks(MinecraftServer server, ServerLevel level) {
        // Recipes (purified_water_bottle uses the neoforge:components ingredient instead of fabric:components)
        long recipes = server.getRecipeManager().getRecipes().stream().filter(holder -> DehydrationMain.MOD_ID.equals(holder.id().getNamespace())).count();
        check("recipes loaded", () -> recipes, recipes == 18 && server.getRecipeManager().byKey(DehydrationMain.identifierOf("purified_water_bottle")).isPresent());

        // Brewing (RegisterBrewingRecipesEvent)
        ItemStack waterPotion = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        check("brewing water + charcoal", () -> "", server.potionBrewing().hasMix(waterPotion, new ItemStack(Items.CHARCOAL)));

        // Cauldron and dispenser behaviors registered in common setup
        check("cauldron behaviors", () -> "", CauldronInteraction.EMPTY.map().containsKey(ItemInit.PURIFIED_BUCKET) && CauldronInteraction.WATER.map().containsKey(ItemInit.WATER_BOWL)
                && CauldronInteraction.WATER.map().containsKey(Items.BOWL));

        // hydration_items data (DataLoader via AddReloadListenerEvent)
        check("hydration templates", () -> DehydrationMain.HYDRATION_TEMPLATES.size(), !DehydrationMain.HYDRATION_TEMPLATES.isEmpty());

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
