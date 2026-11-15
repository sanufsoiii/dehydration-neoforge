package net.dehydration.init;

import net.dehydration.access.PlayerAccess;
import net.dehydration.access.ServerPlayerAccess;
import net.dehydration.access.ThirstManagerAccess;
import net.dehydration.network.ThirstServerPacket;
import net.dehydration.thirst.ThirstManager;
import net.dehydration.util.ThirstHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.BinomialDistributionGenerator;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public class EventInit {

    public static void init() {
        // Fabric: ServerPlayConnectionEvents.JOIN -> end of PlayerList.placeNewPlayer
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                ThirstServerPacket.writeS2CExcludedSyncPacket(player, ((ThirstManagerAccess) player).getThirstManager().hasThirst());
                ThirstServerPacket.writeS2CHydrationTemplateSyncPacket(player);
            }
        });

        // Fabric: ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD -> end of ServerPlayer.changeDimension
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                // The client re-creates its LocalPlayer on a dimension change (ClientPacketListener.handleRespawn),
                // so its ThirstManager starts at the default level. ServerPlayer.changeDimension does not call
                // teleportTo, therefore the synced level has to be invalidated here as well; the next doTick then
                // sends the real level to the new client player. Without this the HUD shows a full bar until the
                // next thirst change.
                ((ServerPlayerAccess) player).setSyncedThirstLevel(-1);
                ((ServerPlayerAccess) player).compatSync();
            }
        });

        // Fabric: ServerPlayerEvents.COPY_FROM(oldPlayer, newPlayer, alive) -> PlayerEvent.Clone at the end of ServerPlayer.restoreFrom
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, event -> {
            Player oldPlayer = event.getOriginal();
            Player newPlayer = event.getEntity();
            boolean alive = !event.isWasDeath();
            ((ThirstManagerAccess) newPlayer).getThirstManager().setThirst(((ThirstManagerAccess) oldPlayer).getThirstManager().hasThirst());
            if (alive) {
                ((ThirstManagerAccess) newPlayer).getThirstManager().setThirstLevel(((ThirstManagerAccess) oldPlayer).getThirstManager().getThirstLevel());
                if (newPlayer instanceof ServerPlayerAccess serverPlayerAccess) {
                    serverPlayerAccess.setSyncedThirstLevel(-1);
                }
            }
        });

        // Fabric: ServerPlayerEvents.AFTER_RESPAWN(oldPlayer, newPlayer, alive) -> end of PlayerList.respawn. The old player is
        // not part of the NeoForge event; hasThirst was already copied to the new player in PlayerEvent.Clone.
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer newPlayer) {
                ThirstServerPacket.writeS2CExcludedSyncPacket(newPlayer, ((ThirstManagerAccess) newPlayer).getThirstManager().hasThirst());
            }
        });

        // Fabric: LootTableEvents.MODIFY
        NeoForge.EVENT_BUS.addListener(LootTableLoadEvent.class, event -> {
            ResourceKey<LootTable> key = event.getKey();
            LootTable table = event.getTable();
            if (key.equals(BuiltInLootTables.SPAWN_BONUS_CHEST)) {
                LootPool bottlePool = LootPool.lootPool().add(LootItem.lootTableItem(Items.GLASS_BOTTLE)).setRolls(BinomialDistributionGenerator.binomial(5, 0.9F)).build();
                table.addPool(bottlePool);
                LootPool bowlPool = LootPool.lootPool().add(LootItem.lootTableItem(ItemInit.PURIFIED_WATER_BOWL)).setRolls(BinomialDistributionGenerator.binomial(2, 0.6F)).build();
                table.addPool(bowlPool);
            } else if (key.equals(BuiltInLootTables.VILLAGE_BUTCHER) || key.equals(BuiltInLootTables.VILLAGE_CARTOGRAPHER) || key.equals(BuiltInLootTables.VILLAGE_SHEPHERD)) {
                LootPool bowlPool = LootPool.lootPool().add(LootItem.lootTableItem(ItemInit.PURIFIED_WATER_BOWL)).setRolls(BinomialDistributionGenerator.binomial(4, 0.3F)).build();
                table.addPool(bowlPool);
                LootPool bucketPool = LootPool.lootPool().add(LootItem.lootTableItem(ItemInit.PURIFIED_BUCKET)).setRolls(BinomialDistributionGenerator.binomial(1, 0.3F)).build();
                table.addPool(bucketPool);
            }
        });

        // Fabric: UseItemCallback (a non-PASS result skips the vanilla item use on both sides)
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, event -> {
            InteractionResultHolder<ItemStack> result = useItem(event.getEntity(), event.getLevel(), event.getHand());
            if (result.getResult() != InteractionResult.PASS) {
                if (result.getObject() != event.getEntity().getItemInHand(event.getHand())) {
                    event.getEntity().setItemInHand(event.getHand(), result.getObject());
                }
                event.setCancellationResult(result.getResult());
                event.setCanceled(true);
            }
        });

        // Fabric: UseBlockCallback (a non-PASS result skips the vanilla block and item use on both sides)
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            InteractionResult result = useBlock(event.getEntity(), event.getLevel(), event.getHand());
            if (result != InteractionResult.PASS) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        });

        // Fabric: FabricBrewingRecipeRegistryBuilder.BUILD
        NeoForge.EVENT_BUS.addListener(RegisterBrewingRecipesEvent.class, event -> {
            PotionBrewing.Builder builder = event.getBuilder();
            builder.addMix(Potions.WATER, Items.CHARCOAL, ItemInit.PURIFIED_WATER);
            builder.addMix(Potions.WATER, Items.KELP, ItemInit.PURIFIED_WATER);
            builder.addMix(ItemInit.PURIFIED_WATER, Items.GHAST_TEAR, ItemInit.HYDRATION);
        });
    }

    private static InteractionResultHolder<ItemStack> useItem(Player player, Level world, InteractionHand hand) {
        if (!player.isCreative() && !player.isSpectator() && player.isShiftKeyDown() && player.getItemInHand(hand).is(Items.BOWL)) {
            HitResult hitResult = player.pick(player.blockInteractionRange(), 0.0F, true);
            BlockPos blockPos = ((BlockHitResult) hitResult).getBlockPos();
            if (world.mayInteract(player, blockPos) && world.getFluidState(blockPos).is(FluidTags.WATER)) {
                if (world.getFluidState(blockPos).isSource()) {
                    world.playSound(null, blockPos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0f, 1.0f);
                    if (!world.isClientSide()) {
                        ItemStack itemStack = new ItemStack(ItemInit.WATER_BOWL);
                        if (world.getFluidState(blockPos).is(TagInit.PURIFIED_WATER)) {
                            itemStack = new ItemStack(ItemInit.PURIFIED_WATER_BOWL);
                        }
                        player.awardStat(Stats.ITEM_USED.get(Items.BOWL));
                        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, itemStack));
                        ThirstHelper.drainWaterSource(player, world, blockPos);
                    }
                    return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), true);
                } else {
                    return InteractionResultHolder.pass(player.getItemInHand(hand));
                }
            }
        }
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    private static InteractionResult useBlock(Player player, Level world, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && !player.isCreative() && !player.isSpectator() && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            HitResult hitResult = player.pick(player.blockInteractionRange(), 0.0F, true);
            BlockPos blockPos = ((BlockHitResult) hitResult).getBlockPos();
            if (world.mayInteract(player, blockPos) && world.getFluidState(blockPos).is(FluidTags.WATER)) {
                if (world.getFluidState(blockPos).isSource() || ConfigInit.CONFIG.allow_non_flowing_water_sip) {
                    ThirstManager thirstManager = ((ThirstManagerAccess) player).getThirstManager();
                    if (thirstManager.isNotFull()) {
                        int drinkTime = ((PlayerAccess) player).getDrinkTime();
                        if (world.isClientSide() && drinkTime % 3 == 0)
                            player.playSound(SoundEvents.GENERIC_DRINK, 0.5f, world.getRandom().nextFloat() * 0.1f + 0.9f);

                        if (drinkTime > 20) {
                            if (!world.isClientSide()) {
                                thirstManager.add(ConfigInit.CONFIG.water_souce_quench);
                                if (!world.getFluidState(blockPos).is(TagInit.PURIFIED_WATER)) {
                                    float sipThirstChance = ConfigInit.CONFIG.water_sip_thirst_chance;
                                    if (world.getBiome(blockPos).is(BiomeTags.IS_RIVER)) {
                                        sipThirstChance = sipThirstChance / 2f;
                                    }
                                    if (world.getRandom().nextFloat() <= sipThirstChance) {
                                        player.addEffect(new MobEffectInstance(EffectInit.THIRST, ConfigInit.CONFIG.water_sip_thirst_duration, 1, false, false, true));
                                    }
                                }
                                if (!ConfigInit.CONFIG.allow_non_flowing_water_sip && world.getFluidState(blockPos).isSource()) {
                                    ThirstHelper.drainWaterSource(player, world, blockPos);
                                }
                            } else {
                                world.playSound(player, player.getX(), player.getY(), player.getZ(), SoundInit.WATER_SIP_EVENT, SoundSource.PLAYERS, 1.0F,
                                        0.9F + (world.getRandom().nextFloat() / 5F));
                            }
                            ((PlayerAccess) player).setDrinkTime(0);
                            return InteractionResult.SUCCESS;
                        }

                        ((PlayerAccess) player).setDrinkTime(drinkTime + 1);
                    }
                }
            }
        }
        return InteractionResult.PASS;
    }
}
