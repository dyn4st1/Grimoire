package com.grimoire.spell;

import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.item.MagicXpCrystalItem;
import com.grimoire.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Spell-specific proficiency growth rules (Lv.1..Lv.5) & server-authoritative XP crystal infusion (v0.5.0).
 *
 * Different spell archetypes grow in distinct, purposeful ways (NEVER one mechanical flat formula):
 * - Offensive spells: tailored damage, range/pierce, chant/cooldown improvements
 * - Healing (Vital Breath): stronger healing & shorter chant/cooldown
 * - Defensive (Stone Aegis, Crystal Bastion): larger shield HP, longer duration, shorter cooldown
 * - Mobility (Flash Step): longer dash reach & shorter cooldown
 * - Control (Frost Ring, Gravity Anchor): wider radius, longer slow/pull & shorter cooldown
 *
 * Casting at air NEVER grants mastery XP — only legitimate XP crystals, quests, and promotions do!
 */
public final class SpellMasteryRules {
    private SpellMasteryRules() {}

    public static int getLevel(ServerPlayer player, ResourceLocation spellId) {
        if (player == null || spellId == null) return 1;
        return HunterDataManager.getProfile(player).getMastery().getLevel(spellId);
    }

    public static float resolveScaledDamage(ResourceLocation spellId, float baseDamage, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (lv == 0) return baseDamage;
        if (WindGustSpell.ID.equals(spellId)) return baseDamage + lv * 0.85F;
        if (RiftSlashSpell.ID.equals(spellId)) return baseDamage + lv * 1.50F;
        if (FrostRingSpell.ID.equals(spellId)) return baseDamage + lv * 0.80F;
        if (EmberSigilSpell.ID.equals(spellId)) return baseDamage + lv * 0.50F;
        if (ThunderLanceSpell.ID.equals(spellId)) return baseDamage + lv * 1.50F;
        if (HunterProfile.RIFT_FAULT_ID.equals(spellId)) return baseDamage + lv * 2.25F;
        if (HunterProfile.GRAVITY_ANCHOR_ID.equals(spellId)) return baseDamage + lv * 1.75F;
        return baseDamage;
    }

    public static float resolveScaledHeal(ResourceLocation spellId, float baseHeal, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (VitalBreathSpell.ID.equals(spellId)) return baseHeal + lv * 1.25F;
        return baseHeal;
    }

    public static float resolveScaledShield(ResourceLocation spellId, float baseShield, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (StoneAegisSpell.ID.equals(spellId)) return baseShield + lv * 1.50F;
        if (HunterProfile.CRYSTAL_BASTION_ID.equals(spellId)) return baseShield + lv * 2.00F;
        return baseShield;
    }

    public static int resolveScaledDurationTicks(ResourceLocation spellId, int baseTicks, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (lv == 0) return baseTicks;
        if (StoneAegisSpell.ID.equals(spellId)) return baseTicks + lv * 10;
        if (HunterProfile.CRYSTAL_BASTION_ID.equals(spellId)) return baseTicks + lv * 10;
        if (FrostRingSpell.ID.equals(spellId)) return baseTicks + lv * 15;
        if (EmberSigilSpell.ID.equals(spellId)) return baseTicks + lv * 10;
        if (HunterProfile.GRAVITY_ANCHOR_ID.equals(spellId)) return baseTicks + lv * 5;
        return baseTicks;
    }

    public static double resolveScaledRange(ResourceLocation spellId, double baseRange, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (lv == 0) return baseRange;
        if (FlashStepSpell.ID.equals(spellId)) return baseRange + lv * 0.45;
        if (RiftSlashSpell.ID.equals(spellId)) return baseRange + lv * 0.75;
        if (FrostRingSpell.ID.equals(spellId)) return baseRange + lv * 0.35;
        if (HunterProfile.RIFT_FAULT_ID.equals(spellId)) return baseRange + lv * 1.0;
        if (HunterProfile.GRAVITY_ANCHOR_ID.equals(spellId)) return baseRange + lv * 0.35;
        return baseRange;
    }

    public static int resolveScaledPierce(ResourceLocation spellId, int basePierce, int level) {
        if (ThunderLanceSpell.ID.equals(spellId)) {
            return basePierce + (level >= 3 ? 1 : 0) + (level >= 5 ? 1 : 0);
        }
        if (HunterProfile.RIFT_FAULT_ID.equals(spellId)) {
            return basePierce + (level >= 4 ? 1 : 0);
        }
        return basePierce;
    }

    public static int resolveScaledChantTicks(ResourceLocation spellId, int baseChantTicks, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (lv == 0 || WorldSeveranceSpell.ID.equals(spellId)) return baseChantTicks;
        int reduction = switch (spellId.getPath()) {
            case "rift_slash", "vital_breath" -> lv * 2;
            case "rift_fault", "gravity_anchor" -> lv * 2;
            default -> lv;
        };
        return Math.max(6, baseChantTicks - reduction);
    }

    public static int resolveScaledCooldownTicks(ResourceLocation spellId, int baseCooldownTicks, int level) {
        int lv = Math.max(0, Math.min(4, level - 1));
        if (lv == 0 || WorldSeveranceSpell.ID.equals(spellId)) return baseCooldownTicks;
        int reduction = switch (spellId.getPath()) {
            case "wind_gust" -> lv * 3;
            case "rift_slash", "thunder_lance" -> lv * 5;
            case "flash_step" -> lv * 6;
            case "frost_ring", "ember_sigil" -> lv * 8;
            case "stone_aegis" -> lv * 15;
            case "vital_breath" -> lv * 25;
            case "rift_fault" -> lv * 8;
            case "gravity_anchor" -> lv * 12;
            case "crystal_bastion" -> lv * 18;
            default -> lv * 4;
        };
        return Math.max(12, baseCooldownTicks - reduction);
    }

    public static String getLevelTitleKey(int level) {
        int clamped = Math.max(1, Math.min(SpellMasteryData.MAX_LEVEL, level));
        return "grimoire.mastery.level." + clamped;
    }

    /**
     * Authoritatively consumes 1 Lesser or Intermediate Magic XP Crystal from the player's inventory
     * and adds XP to the specified unlocked spell, enforcing strict tier scope rules!
     */
    public static boolean applyXpCrystal(ServerPlayer player, ResourceLocation spellId, boolean useIntermediate) {
        if (player == null || !player.isAlive() || spellId == null) return false;
        if (WorldSeveranceSpell.ID.equals(spellId)) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.cannot_level_forbidden")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        Spell spell = SpellRegistry.get(spellId).orElse(null);
        if (spell == null) return false;

        HunterProfile profile = HunterDataManager.getProfile(player);
        if (!profile.isSpellUnlocked(spellId) && !player.isCreative()) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.spell_locked")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        Item crystalItem = useIntermediate
                ? ModItems.INTERMEDIATE_MAGIC_XP_CRYSTAL.get()
                : ModItems.LESSER_MAGIC_XP_CRYSTAL.get();
        if (!(crystalItem instanceof MagicXpCrystalItem xpCrystal)) return false;

        // Enforce strict tier ceiling: E-rank Lesser XP Crystal CANNOT level D-rank+ spells!
        if (!xpCrystal.canApplyToSpellRank(spell.getDefinition().requiredRank())) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.crystal_tier_too_low",
                            spell.getDefinition().requiredRank().getCode())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        SpellMasteryData mastery = profile.getMastery();
        int oldLevel = mastery.getLevel(spellId);
        if (oldLevel >= SpellMasteryData.MAX_LEVEL) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.already_max")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }

        if (!player.isCreative() && !consumeOneItem(player, crystalItem)) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.no_crystal",
                            crystalItem.getDescription())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }

        mastery.addXp(spellId, xpCrystal.getXpAmount());
        int newLevel = mastery.getLevel(spellId);
        HunterDataManager.saveAndSync(player, profile);

        player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                newLevel > oldLevel ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.85F, newLevel > oldLevel ? 1.15F : 1.25F);

        if (newLevel > oldLevel) {
            player.displayClientMessage(Component.translatable("grimoire.mastery.level_up",
                            Component.translatable(spell.getTranslationKey()), newLevel,
                            Component.translatable(getLevelTitleKey(newLevel)))
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        } else {
            player.displayClientMessage(Component.translatable("grimoire.mastery.xp_added",
                            Component.translatable(spell.getTranslationKey()), xpCrystal.getXpAmount())
                    .withStyle(ChatFormatting.AQUA), true);
        }
        return true;
    }

    private static boolean consumeOneItem(ServerPlayer player, Item item) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack st = player.getInventory().items.get(i);
            if (!st.isEmpty() && st.is(item)) {
                st.shrink(1);
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
                return true;
            }
        }
        return false;
    }
}
