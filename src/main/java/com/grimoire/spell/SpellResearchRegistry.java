package com.grimoire.spell;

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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Data-driven server-authoritative research & unlock rules for D-rank+ spells (v0.5.0).
 * Ensures D-rank spells require genuine Hunter Rank D, prerequisite spell mastery level (where applicable),
 * and real dungeon research materials / blueprints consumed atomically on the server.
 */
public final class SpellResearchRegistry {
    public record MaterialReq(Supplier<Item> itemSupplier, int count) {}

    public record ResearchRecipe(
            ResourceLocation spellId,
            HunterRank requiredRank,
            @Nullable ResourceLocation prereqSpellId,
            int prereqMasteryLevel,
            List<MaterialReq> materials
    ) {}

    private static final Map<ResourceLocation, ResearchRecipe> RECIPES = new LinkedHashMap<>();

    static {
        register(new ResearchRecipe(
                HunterProfile.RIFT_FAULT_ID,
                HunterRank.D,
                RiftSlashSpell.ID,
                3,
                List.of(
                        new MaterialReq(ModItems.VEIN_CORE::get, 1),
                        new MaterialReq(ModItems.VOID_CORE::get, 1)
                )
        ));
        register(new ResearchRecipe(
                HunterProfile.GRAVITY_ANCHOR_ID,
                HunterRank.D,
                null,
                1,
                List.of(
                        new MaterialReq(ModItems.HEAVY_ANCHOR_BLUEPRINT::get, 1),
                        new MaterialReq(ModItems.GRAVITY_CRYSTAL::get, 2)
                )
        ));
        register(new ResearchRecipe(
                HunterProfile.CRYSTAL_BASTION_ID,
                HunterRank.D,
                StoneAegisSpell.ID,
                3,
                List.of(
                        new MaterialReq(ModItems.VEIN_CORE::get, 1),
                        new MaterialReq(ModItems.EARTH_CORE::get, 1)
                )
        ));
    }

    private SpellResearchRegistry() {}

    private static void register(ResearchRecipe recipe) {
        RECIPES.put(recipe.spellId(), recipe);
    }

    @Nullable
    public static ResearchRecipe getRecipe(ResourceLocation spellId) {
        return RECIPES.get(spellId);
    }

    public static boolean tryResearchUnlock(ServerPlayer player, ResourceLocation spellId) {
        if (player == null || !player.isAlive() || spellId == null) return false;
        ResearchRecipe recipe = RECIPES.get(spellId);
        if (recipe == null) return false;

        HunterProfile profile = HunterDataManager.getProfile(player);
        if (profile.isSpellUnlocked(spellId)) {
            player.displayClientMessage(Component.translatable("grimoire.research.already_unlocked")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        if (!player.isCreative()) {
            if (!profile.getRank().isAtLeast(recipe.requiredRank())) {
                player.displayClientMessage(Component.translatable("grimoire.research.need_rank",
                                recipe.requiredRank().getCode()).withStyle(ChatFormatting.RED), true);
                return false;
            }
            if (recipe.prereqSpellId() != null) {
                int curLv = profile.getMastery().getLevel(recipe.prereqSpellId());
                if (!profile.isSpellUnlocked(recipe.prereqSpellId()) || curLv < recipe.prereqMasteryLevel()) {
                    Spell pre = SpellRegistry.get(recipe.prereqSpellId()).orElse(null);
                    Component preName = pre != null ? Component.translatable(pre.getTranslationKey()) : Component.literal(recipe.prereqSpellId().getPath());
                    player.displayClientMessage(Component.translatable("grimoire.research.need_mastery",
                                    preName, recipe.prereqMasteryLevel()).withStyle(ChatFormatting.RED), true);
                    return false;
                }
            }
            // Verify ALL materials before consuming ANY
            for (MaterialReq req : recipe.materials()) {
                if (countItem(player, req.itemSupplier().get()) < req.count()) {
                    player.displayClientMessage(Component.translatable("grimoire.research.missing_material",
                                    req.count(), req.itemSupplier().get().getDescription()).withStyle(ChatFormatting.RED), true);
                    return false;
                }
            }
            // Atomic deduction
            for (MaterialReq req : recipe.materials()) {
                consumeItem(player, req.itemSupplier().get(), req.count());
            }
        }

        profile.unlockSpell(spellId);
        HunterDataManager.saveAndSync(player, profile);
        Spell unlocked = SpellRegistry.get(spellId).orElse(null);
        Component name = unlocked != null ? Component.translatable(unlocked.getTranslationKey()) : Component.literal(spellId.toString());
        player.displayClientMessage(Component.translatable("grimoire.research.success", name)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85F, 1.2F);
        return true;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (ItemStack s : player.getInventory().items) {
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }

    private static void consumeItem(ServerPlayer player, Item item, int count) {
        int rem = count;
        for (int i = 0; i < player.getInventory().items.size() && rem > 0; i++) {
            ItemStack s = player.getInventory().items.get(i);
            if (!s.isEmpty() && s.is(item)) {
                int take = Math.min(rem, s.getCount());
                s.shrink(take);
                rem -= take;
            }
        }
    }
}
