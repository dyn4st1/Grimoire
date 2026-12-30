package com.grimoire.hunter;

import com.grimoire.GrimoireMod;
import com.grimoire.equipment.MagicEquipmentManager;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.ActiveSpellEffectManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Authoritative server-side persistence, reward-claiming, spell-unlock, and promotion manager (v0.5.0).
 *
 * v0.5.0 Critical Fix #1:
 * - Inventory.add(stack) can return true EVEN WHEN only part of the stack fit into an existing partial stack!
 *   Both grantOrQueueItems() and claimPendingRewards() now measure exact inserted count via
 *   `int inserted = before - stack.getCount()` so partial-stack overflow is NEVER lost or duplicated!
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HunterDataManager {
    private static final String PROFILE_NBT_KEY = GrimoireMod.MOD_ID + "_hunter_v4";

    private HunterDataManager() {}

    private static CompoundTag persistedRoot(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, 10)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static HunterProfile getProfile(ServerPlayer player) {
        CompoundTag persisted = persistedRoot(player);
        HunterProfile profile = HunterProfile.fromNbt(persisted.getCompound(PROFILE_NBT_KEY));
        if (!profile.isInitialized()) {
            profile.initializeNewHunter();
            persisted.put(PROFILE_NBT_KEY, profile.toNbt());
        } else {
            profile.ensureMinimumDefaults();
        }
        return profile;
    }

    public static void saveAndSync(ServerPlayer player, HunterProfile profile) {
        persistedRoot(player).put(PROFILE_NBT_KEY, profile.toNbt());
        sync(player, profile);
    }

    public static HunterProfile update(ServerPlayer player, Consumer<HunterProfile> mutator) {
        HunterProfile profile = getProfile(player);
        mutator.accept(profile);
        saveAndSync(player, profile);
        return profile;
    }

    public static void sync(ServerPlayer player) {
        sync(player, getProfile(player));
    }

    public static void sync(ServerPlayer player, HunterProfile profile) {
        com.grimoire.dungeon.DungeonManager.populateActiveState(player, profile);
        ActiveSpellEffectManager.populateShieldState(player, profile);
        profile.getEquipment().populateSyncedCooldowns(MagicEquipmentManager.getOverworldTime(player));
        NetworkHandler.sendToPlayer(player, new HunterPackets.S2CHunterProfileSyncPacket(profile));
    }

    public static boolean canCastSpell(ServerPlayer player, ResourceLocation spellId) {
        if (player == null || player.isSpectator() || spellId == null) return false;
        return getProfile(player).canCastSpell(spellId, player.isCreative());
    }

    @Nullable
    public static ResourceLocation getSelectedSpellId(ServerPlayer player) {
        return getProfile(player).getSelectedSpellId();
    }

    public static void selectSlot(ServerPlayer player, int slotIndex) {
        update(player, p -> p.setSelectedSlot(slotIndex));
    }

    public static void assignSlot(ServerPlayer player, int slotIndex, @Nullable ResourceLocation spellId) {
        boolean creative = player.isCreative();
        if (spellId != null && com.grimoire.spell.SpellRegistry.get(spellId).isEmpty()) {
            return;
        }
        update(player, p -> p.setCastSlot(slotIndex, spellId, creative));
    }

    /**
     * Unlocks a spell for the player (idempotent), auto-slots it if one of the 4 slots is free, and notifies them.
     */
    public static boolean unlockSpellWithNotice(ServerPlayer player, ResourceLocation spellId) {
        HunterProfile profile = getProfile(player);
        if (!profile.unlockSpell(spellId)) {
            return false;
        }
        int autoSlot = profile.autoSlotIfFree(spellId);
        saveAndSync(player, profile);

        Component spellName = com.grimoire.spell.SpellRegistry.get(spellId)
                .map(s -> (Component) Component.translatable(s.getTranslationKey()))
                .orElse(Component.literal(spellId.toString()));
        player.displayClientMessage(
                Component.translatable("grimoire.spell.unlocked_toast", spellName)
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                false
        );
        if (autoSlot >= 0) {
            player.displayClientMessage(
                    Component.translatable("grimoire.spell.auto_slotted", spellName, autoSlot + 1)
                            .withStyle(ChatFormatting.GRAY),
                    false
            );
        }
        return true;
    }

    public static void completeQuest(ServerPlayer player, QuestId quest) {
        HunterProfile profile = getProfile(player);
        boolean newlyDone = profile.completeQuest(quest);
        if (newlyDone) {
            saveAndSync(player, profile);
            player.displayClientMessage(
                    Component.translatable("grimoire.quest.completed_toast", quest.getTitle())
                            .withStyle(ChatFormatting.GOLD),
                    false
            );
        }

        // Automatically unlock Flash Step (闪步) once both starter tutorials (Wind Gust + Rift Slash) are completed
        if (profile.isQuestCompleted(QuestId.CAST_WIND_GUST)
                && profile.isQuestCompleted(QuestId.CAST_RIFT_SLASH)
                && !profile.isSpellUnlocked(HunterProfile.FLASH_STEP_ID)) {
            unlockSpellWithNotice(player, HunterProfile.FLASH_STEP_ID);
        }
    }

    /**
     * Exact partial-stack-safe insertion helper: inserts as many items of `item` up to `count`
     * into `player.getInventory()` as physically fit, NEVER losing partial remainders when
     * `Inventory.add(stack)` returns true after a partial merge!
     *
     * @return exact number of items actually inserted into the player's inventory
     */
    private static int insertExactIntoInventory(ServerPlayer player, Item item, int totalCount) {
        int remaining = totalCount;
        int insertedTotal = 0;
        int maxStack = Math.max(1, item.getMaxStackSize());

        while (remaining > 0) {
            int batch = Math.min(remaining, maxStack);
            ItemStack stack = new ItemStack(item, batch);
            player.getInventory().add(stack);
            // Measure ACTUAL leftover in `stack` regardless of boolean return value of Inventory.add()!
            int leftoverInBatch = stack.isEmpty() ? 0 : stack.getCount();
            int insertedThisBatch = batch - leftoverInBatch;
            if (insertedThisBatch <= 0) {
                break; // Inventory cannot accept any more of this item
            }
            insertedTotal += insertedThisBatch;
            remaining -= insertedThisBatch;
            if (leftoverInBatch > 0) {
                break; // Partial batch filled the last available space for this item
            }
        }
        return insertedTotal;
    }

    /**
     * Grants item rewards into the player's inventory; any remainder that cannot fit (including
     * partial-stack overflow!) is preserved persistently in HunterProfile.pendingRewards.
     *
     * @return exact count of items kept in pending queue due to insufficient inventory space
     */
    public static int grantOrQueueItems(ServerPlayer player, List<HunterProfile.PendingItemReward> rewards) {
        if (player == null || rewards == null || rewards.isEmpty()) return 0;
        HunterProfile profile = getProfile(player);
        int queuedTotal = 0;

        for (HunterProfile.PendingItemReward r : rewards) {
            Item item = ForgeRegistries.ITEMS.getValue(r.itemId());
            if (item == null || r.count() <= 0) continue;

            int inserted = insertExactIntoInventory(player, item, r.count());
            int leftover = r.count() - inserted;
            if (leftover > 0) {
                profile.addPendingReward(r.itemId(), leftover);
                queuedTotal += leftover;
            }
        }

        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        saveAndSync(player, profile);
        return queuedTotal;
    }

    /**
     * Claims as many stored pending rewards as physically fit in the player's inventory,
     * preserving exact partial leftovers without ever losing or duplicating a single item!
     *
     * @return exact count of items transferred from pendingRewards into player inventory
     */
    public static int claimPendingRewards(ServerPlayer player) {
        HunterProfile profile = getProfile(player);
        List<HunterProfile.PendingItemReward> current = profile.getPendingRewards();
        if (current.isEmpty()) {
            return 0;
        }

        List<HunterProfile.PendingItemReward> stillPending = new ArrayList<>();
        int claimedCount = 0;

        for (HunterProfile.PendingItemReward r : current) {
            Item item = ForgeRegistries.ITEMS.getValue(r.itemId());
            if (item == null || r.count() <= 0) continue;

            int inserted = insertExactIntoInventory(player, item, r.count());
            claimedCount += inserted;
            int leftover = r.count() - inserted;
            if (leftover > 0) {
                stillPending.add(new HunterProfile.PendingItemReward(r.itemId(), leftover));
            }
        }

        profile.setPendingRewards(stillPending);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        saveAndSync(player, profile);

        if (claimedCount > 0) {
            player.displayClientMessage(
                    Component.translatable("grimoire.rewards.claimed_some", claimedCount).withStyle(ChatFormatting.GREEN),
                    true
            );
        }
        if (!stillPending.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("grimoire.rewards.still_pending", stillPending.size()).withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
        return claimedCount;
    }

    /**
     * Authoritative E -> D promotion requiring 3 distinct E-rank dungeons + Promotion Trial completion.
     * Strictly idempotent; grants bonus starter mastery XP on first formal promotion.
     */
    public static boolean attemptPromoteToD(ServerPlayer player) {
        HunterProfile profile = getProfile(player);
        if (!profile.tryPromoteToD()) {
            if (profile.getRank().isAtLeast(HunterRank.D)) {
                player.displayClientMessage(
                        Component.translatable("grimoire.promotion.already_d").withStyle(ChatFormatting.GRAY),
                        true
                );
            } else if (!profile.isPromotionTrialDUnlocked()) {
                player.displayClientMessage(
                        Component.translatable("grimoire.promotion.need_three_dungeons",
                                profile.getDistinctClearedEDungeonCount(),
                                HunterProfile.REQUIRED_DISTINCT_E_DUNGEONS).withStyle(ChatFormatting.RED),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.translatable("grimoire.promotion.need_trial").withStyle(ChatFormatting.GOLD),
                        true
                );
            }
            return false;
        }

        // Promotion bonus: +50 mastery XP to Rift Slash & Stone Aegis (if unlocked) to encourage D-rank progression
        profile.getMastery().addXp(HunterProfile.RIFT_SLASH_ID, 50);
        if (profile.isSpellUnlocked(HunterProfile.STONE_AEGIS_ID)) {
            profile.getMastery().addXp(HunterProfile.STONE_AEGIS_ID, 50);
        }

        saveAndSync(player, profile);
        player.serverLevel().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                ModSounds.PROMOTION_CHIME.get(),
                SoundSource.PLAYERS,
                0.95F,
                1.0F
        );
        player.displayClientMessage(
                Component.translatable("grimoire.promotion.success_d").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                false
        );
        GrimoireMod.LOGGER.info("Hunter {} promoted from Rank E to Rank D after 3 distinct dungeons + Promotion Trial.",
                player.getGameProfile().getName());
        return true;
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag persisted = persistedRoot(player);
        boolean firstAwakening = !persisted.contains(PROFILE_NBT_KEY, 10)
                || !persisted.getCompound(PROFILE_NBT_KEY).getBoolean("Initialized");
        HunterProfile profile = getProfile(player);
        saveAndSync(player, profile);

        if (firstAwakening) {
            player.displayClientMessage(
                    Component.translatable("grimoire.awakening.welcome").withStyle(ChatFormatting.GOLD),
                    false
            );
            player.displayClientMessage(
                    Component.translatable("grimoire.awakening.controls").withStyle(ChatFormatting.GRAY),
                    false
            );
        } else if (!profile.getPendingRewards().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("grimoire.rewards.pending_login_hint", profile.getPendingRewards().size())
                            .withStyle(ChatFormatting.GOLD),
                    false
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        CompoundTag oldPersisted = persistedRoot(event.getOriginal());
        if (oldPersisted.contains(PROFILE_NBT_KEY, 10)) {
            persistedRoot(event.getEntity()).put(PROFILE_NBT_KEY, oldPersisted.getCompound(PROFILE_NBT_KEY).copy());
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }
}
