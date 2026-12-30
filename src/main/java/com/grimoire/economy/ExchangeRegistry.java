package com.grimoire.economy;

import com.grimoire.GrimoireMod;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven server-authoritative Grimoire Material Exchange Store (v0.5.0).
 *
 * Uses Fallen Realm Crystals as universal currency. Strictly validates Hunter rank and
 * exact inventory crystal count, deducts crystals atomically FIRST, and delivers purchased
 * items through HunterDataManager.grantOrQueueItems (so full inventory queues safely into pendingRewards!).
 */
public final class ExchangeRegistry {
    public record ExchangeOffer(
            String id,
            ResourceLocation rewardItemId,
            int rewardCount,
            int crystalCost,
            HunterRank requiredRank,
            String descKey
    ) {}

    private static final Map<String, ExchangeOffer> OFFERS = new LinkedHashMap<>();

    static {
        register(new ExchangeOffer(
                "lesser_xp_crystal",
                GrimoireMod.id("lesser_magic_xp_crystal"), 1, 2,
                HunterRank.E, "grimoire.exchange.lesser_xp.desc"
        ));
        register(new ExchangeOffer(
                "recovery_potion",
                GrimoireMod.id("recovery_potion"), 1, 2,
                HunterRank.E, "grimoire.exchange.recovery.desc"
        ));
        register(new ExchangeOffer(
                "ward_potion",
                GrimoireMod.id("ward_potion"), 1, 3,
                HunterRank.E, "grimoire.exchange.ward.desc"
        ));
        register(new ExchangeOffer(
                "amplification_potion",
                GrimoireMod.id("amplification_potion"), 1, 4,
                HunterRank.E, "grimoire.exchange.amplification.desc"
        ));
        register(new ExchangeOffer(
                "intermediate_xp_crystal",
                GrimoireMod.id("intermediate_magic_xp_crystal"), 1, 6,
                HunterRank.D, "grimoire.exchange.intermediate_xp.desc"
        ));
        register(new ExchangeOffer(
                "gravity_crystal_pack",
                GrimoireMod.id("gravity_crystal"), 2, 8,
                HunterRank.D, "grimoire.exchange.gravity_pack.desc"
        ));
    }

    private ExchangeRegistry() {}

    private static void register(ExchangeOffer offer) {
        OFFERS.put(offer.id(), offer);
    }

    public static List<ExchangeOffer> getAll() {
        return List.copyOf(OFFERS.values());
    }

    public static Map<String, ExchangeOffer> asMap() {
        return Collections.unmodifiableMap(OFFERS);
    }

    @Nullable
    public static ExchangeOffer get(String id) {
        return id != null ? OFFERS.get(id) : null;
    }

    public static int countCrystals(ServerPlayer player) {
        if (player == null) return 0;
        Item crystal = ModItems.FALLEN_REALM_CRYSTAL.get();
        int total = 0;
        for (ItemStack st : player.getInventory().items) {
            if (!st.isEmpty() && st.is(crystal)) total += st.getCount();
        }
        return total;
    }

    /**
     * Atomically verifies rank & currency, deducts Fallen Realm Crystals, and grants purchased item
     * (safely routing any inventory overflow into HunterProfile.pendingRewards — never loses or dupes items!).
     */
    public static boolean tryExchange(ServerPlayer player, String offerId) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        ExchangeOffer offer = get(offerId);
        if (offer == null) return false;

        HunterProfile profile = HunterDataManager.getProfile(player);
        if (!player.isCreative() && !profile.getRank().isAtLeast(offer.requiredRank())) {
            player.displayClientMessage(
                    Component.translatable("grimoire.exchange.rank_locked", offer.requiredRank().getCode())
                            .withStyle(ChatFormatting.RED),
                    true
            );
            return false;
        }

        if (!player.isCreative()) {
            int available = countCrystals(player);
            if (available < offer.crystalCost()) {
                player.displayClientMessage(
                        Component.translatable("grimoire.exchange.insufficient_crystals", offer.crystalCost(), available)
                                .withStyle(ChatFormatting.RED),
                        true
                );
                return false;
            }
            if (!deductCrystals(player, offer.crystalCost())) {
                return false;
            }
        }

        int overflow = HunterDataManager.grantOrQueueItems(
                player,
                List.of(new HunterProfile.PendingItemReward(offer.rewardItemId(), offer.rewardCount()))
        );
        player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.25F);

        if (overflow > 0) {
            player.displayClientMessage(
                    Component.translatable("grimoire.exchange.success_overflow", overflow)
                            .withStyle(ChatFormatting.GOLD),
                    true
            );
        } else {
            player.displayClientMessage(
                    Component.translatable("grimoire.exchange.success")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
        }
        return true;
    }

    private static boolean deductCrystals(ServerPlayer player, int cost) {
        if (cost <= 0) return true;
        if (countCrystals(player) < cost) return false;
        Item crystal = ModItems.FALLEN_REALM_CRYSTAL.get();
        int remaining = cost;
        for (int i = 0; i < player.getInventory().items.size() && remaining > 0; i++) {
            ItemStack st = player.getInventory().items.get(i);
            if (!st.isEmpty() && st.is(crystal)) {
                int take = Math.min(remaining, st.getCount());
                st.shrink(take);
                remaining -= take;
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return remaining == 0;
    }
}
