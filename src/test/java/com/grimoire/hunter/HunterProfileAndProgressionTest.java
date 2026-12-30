package com.grimoire.hunter;

import com.grimoire.GrimoireMod;
import com.grimoire.api.HunterSpecialty;
import com.grimoire.api.MagicAttribute;
import com.grimoire.config.IncantationLanguage;
import com.grimoire.equipment.AppearanceMode;
import com.grimoire.equipment.MagicEquipmentData;
import com.grimoire.quest.QuestId;
import com.grimoire.spell.CastType;
import com.grimoire.spell.EmberSigilSpell;
import com.grimoire.spell.FlashStepSpell;
import com.grimoire.spell.FrostRingSpell;
import com.grimoire.spell.InstantBehavior;
import com.grimoire.spell.RiftSlashSpell;
import com.grimoire.spell.SpellMasteryData;
import com.grimoire.spell.SpellRegistry;
import com.grimoire.spell.StoneAegisSpell;
import com.grimoire.spell.ThunderLanceSpell;
import com.grimoire.spell.VitalBreathSpell;
import com.grimoire.spell.WindGustSpell;
import com.grimoire.spell.WorldSeveranceSpell;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HunterProfileAndProgressionTest {

    @Test
    @DisplayName("New Hunter awakens at Rank E with Wind Gust & Rift Slash; other spells remain locked in Survival")
    void newHunterAwakeningDefaults() {
        HunterProfile profile = new HunterProfile();
        profile.initializeNewHunter();

        assertTrue(profile.isInitialized());
        assertEquals(HunterRank.E, profile.getRank());
        assertTrue(profile.isSpellUnlocked(WindGustSpell.ID));
        assertTrue(profile.isSpellUnlocked(RiftSlashSpell.ID));
        assertFalse(profile.isSpellUnlocked(FlashStepSpell.ID));
        assertFalse(profile.isSpellUnlocked(VitalBreathSpell.ID));
        assertFalse(profile.isSpellUnlocked(StoneAegisSpell.ID));
        assertFalse(profile.isSpellUnlocked(FrostRingSpell.ID));
        assertFalse(profile.isSpellUnlocked(EmberSigilSpell.ID));
        assertFalse(profile.isSpellUnlocked(ThunderLanceSpell.ID));
        assertFalse(profile.isSpellUnlocked(WorldSeveranceSpell.ID));

        assertFalse(profile.canCastSpell(WorldSeveranceSpell.ID, false), "Survival cannot cast locked World Severance");
        assertTrue(profile.canCastSpell(WorldSeveranceSpell.ID, true), "Creative can test World Severance");
        assertEquals(WindGustSpell.ID, profile.getRadialSlot(0));
        assertEquals(RiftSlashSpell.ID, profile.getRadialSlot(1));
        assertTrue(profile.isQuestCompleted(QuestId.OBTAIN_GRIMOIRE));
        assertFalse(profile.isPromotionTrialDUnlocked());
        assertFalse(profile.canPromoteToD());
    }

    @Test
    @DisplayName("E -> D promotion strictly requires 3 DISTINCT E-rank dungeons + Promotion Trial (rejects repeats)")
    void threeDistinctDungeonsAndPromotionTrialRequirement() {
        HunterProfile profile = new HunterProfile();
        profile.initializeNewHunter();

        ResourceLocation forest = GrimoireMod.id("withered_forest");
        ResourceLocation mine = GrimoireMod.id("silent_mine");
        ResourceLocation frost = GrimoireMod.id("permafrost_wastes");

        // Repeat clearing the same dungeon 5 times MUST NOT satisfy the 3-distinct requirement!
        for (int i = 0; i < 5; i++) {
            profile.recordDungeonClear(forest);
        }
        assertEquals(5, profile.getTotalClears());
        assertEquals(1, profile.getDistinctClearedEDungeonCount());
        assertFalse(profile.isPromotionTrialDUnlocked(), "5 clears of 1 dungeon must NOT unlock Trial");
        assertFalse(profile.canPromoteToD());
        assertFalse(profile.tryPromoteToD());

        // Second distinct dungeon -> still 2/3
        profile.recordDungeonClear(mine);
        assertEquals(2, profile.getDistinctClearedEDungeonCount());
        assertFalse(profile.isPromotionTrialDUnlocked());

        // Third distinct dungeon -> Trial unlocked, but promotion STILL blocked until Trial is cleared!
        profile.recordDungeonClear(frost);
        assertEquals(3, profile.getDistinctClearedEDungeonCount());
        assertTrue(profile.isQuestCompleted(QuestId.CLEAR_THREE_E_DUNGEONS));
        assertTrue(profile.isPromotionTrialDUnlocked(), "3 distinct E-rank dungeons must unlock Promotion Trial");
        assertFalse(profile.canPromoteToD(), "Cannot promote to Rank D before passing Promotion Trial");
        assertFalse(profile.tryPromoteToD());

        // Complete Promotion Trial -> now eligible!
        profile.markPromotionTrialDCompleted();
        assertTrue(profile.isPromotionTrialDCompleted());
        assertTrue(profile.isQuestCompleted(QuestId.COMPLETE_PROMOTION_TRIAL));
        assertTrue(profile.canPromoteToD());
        assertTrue(profile.tryPromoteToD(), "First E -> D promotion after 3 distinct + Trial must succeed");
        assertEquals(HunterRank.D, profile.getRank());
        assertTrue(profile.isQuestCompleted(QuestId.CLEAR_AND_PROMOTE_D));

        // Strictly idempotent: repeat promotion rejected
        assertFalse(profile.canPromoteToD());
        assertFalse(profile.tryPromoteToD(), "Duplicate promotion must be rejected");
    }

    @Test
    @DisplayName("Idempotent first-clear claims, persistent pending reward overflow queue, and full NBT round-trip")
    void idempotentClaimsPendingOverflowAndNbtRoundTrip() {
        HunterProfile profile = new HunterProfile();
        profile.initializeNewHunter();

        ResourceLocation forest = GrimoireMod.id("withered_forest");
        assertTrue(profile.tryClaimFirstClear(forest), "First-clear claim must return true once");
        assertFalse(profile.tryClaimFirstClear(forest), "Duplicate first-clear claim must return false");
        assertTrue(profile.hasClaimedFirstClear(forest));

        // Overflow pending reward stacking & persistence
        ResourceLocation crystal = GrimoireMod.id("fallen_realm_crystal");
        ResourceLocation bread = ResourceLocation.tryParse("minecraft:bread");
        profile.addPendingReward(crystal, 3);
        profile.addPendingReward(bread, 4);
        profile.addPendingReward(crystal, 2); // merges into crystal x5
        assertEquals(2, profile.getPendingRewardTotalStacks());
        assertEquals(5, profile.getPendingRewards().get(0).count());

        profile.unlockSpell(FlashStepSpell.ID);
        profile.unlockSpell(VitalBreathSpell.ID);
        int slot = profile.autoSlotIfFree(FlashStepSpell.ID);
        assertEquals(2, slot);

        profile.recordDungeonClear(forest);
        profile.recordDungeonClear(GrimoireMod.id("silent_mine"));
        profile.recordDungeonClear(GrimoireMod.id("amber_ruins"));
        profile.markPromotionTrialDCompleted();
        assertTrue(profile.tryPromoteToD());
        profile.setReturnPoint(ResourceLocation.tryParse("minecraft:overworld"), 42.5, 70.0, -18.25, 45.0F, 0.0F);

        CompoundTag nbt = profile.toNbt();
        HunterProfile loaded = HunterProfile.fromNbt(nbt);

        assertEquals(HunterRank.D, loaded.getRank());
        assertTrue(loaded.isPromotionTrialDCompleted());
        assertTrue(loaded.isFirstPromotionClaimed());
        assertTrue(loaded.hasClaimedFirstClear(forest));
        assertFalse(loaded.tryClaimFirstClear(forest), "Loaded profile must retain first-clear claim guard");
        assertEquals(3, loaded.getDistinctClearedEDungeonCount());
        assertEquals(2, loaded.getPendingRewardTotalStacks());
        assertEquals(5, loaded.getPendingRewards().get(0).count());
        assertEquals(FlashStepSpell.ID, loaded.getRadialSlot(2));
        assertTrue(loaded.hasReturnPoint());
        assertEquals(42.5, loaded.getReturnX(), 1e-6);
    }

    @Test
    @DisplayName("All 12 spells (8 E + 3 D + Forbidden), concurrency policies, and universal trilingual incantations are registered cleanly")
    void allNineSpellsAndUniversalTrilingualIncantations() {
        assertEquals(6, HunterRank.values().length);
        assertEquals(11, MagicAttribute.values().length); // 9 classic + LIFE + GRAVITY
        assertEquals(6, HunterSpecialty.values().length);
        assertEquals(4, CastType.values().length);
        assertEquals(12, SpellRegistry.getAll().size());
        assertEquals(8, QuestId.values().length);

        // Concurrency policies for instant spells
        assertEquals(InstantBehavior.BLOCK_DURING_CHANT, SpellRegistry.WIND_GUST.getDefinition().instantBehavior());
        assertEquals(InstantBehavior.INTERRUPT_CHANT, SpellRegistry.FLASH_STEP.getDefinition().instantBehavior());
        assertEquals(InstantBehavior.ALLOW_DURING_CHANT, SpellRegistry.STONE_AEGIS.getDefinition().instantBehavior());
        assertEquals(InstantBehavior.ALLOW_DURING_CHANT, SpellRegistry.CRYSTAL_BASTION.getDefinition().instantBehavior());

        // Universal trilingual incantation verification for all 5 basic CHANTED spells
        var basicChanted = java.util.List.of(
                SpellRegistry.RIFT_SLASH,
                SpellRegistry.VITAL_BREATH,
                SpellRegistry.FROST_RING,
                SpellRegistry.EMBER_SIGIL,
                SpellRegistry.THUNDER_LANCE
        );
        for (var spell : basicChanted) {
            assertEquals(CastType.CHANTED, spell.getCastType());
            var inc = spell.getDefinition().incantation();
            assertFalse(inc.isEmpty(), spell.getId() + " must define universal trilingual incantation");
            for (IncantationLanguage lang : IncantationLanguage.values()) {
                String[] lines = inc.getLines(lang);
                assertTrue(lines.length >= 2, spell.getId() + " must have segmented verses for " + lang);
                for (String line : lines) {
                    assertFalse(line.isBlank(), spell.getId() + " blank verse in " + lang);
                }
            }
        }
        // Verify exact required Chinese incantation text
        assertEquals("空间为纸，裂隙为刃。", String.join("", SpellRegistry.RIFT_SLASH.getDefinition().incantation().getLines(IncantationLanguage.ZH)));
        assertEquals("残息复燃，生命回响。", String.join("", SpellRegistry.VITAL_BREATH.getDefinition().incantation().getLines(IncantationLanguage.ZH)));
        assertEquals("寒意凝结，万物渐寂。", String.join("", SpellRegistry.FROST_RING.getDefinition().incantation().getLines(IncantationLanguage.ZH)));
        assertEquals("余烬为种，烈焰苏醒。", String.join("", SpellRegistry.EMBER_SIGIL.getDefinition().incantation().getLines(IncantationLanguage.ZH)));
        assertEquals("雷霆汇聚，贯穿虚空。", String.join("", SpellRegistry.THUNDER_LANCE.getDefinition().incantation().getLines(IncantationLanguage.ZH)));
    }

    @Test
    @DisplayName("v0.4.1 -> v0.5.0 save migration converts 6 slots safely to 4 slots and preserves all progress")
    void legacyV041SaveMigrationToV050() {
        // Construct authentic v0.4.1 NBT (no DataVersion, 6 RadialSlots, no MagicEquipment/SpellMastery)
        CompoundTag legacy = new CompoundTag();
        legacy.putBoolean("Initialized", true);
        legacy.putString("Rank", "D");
        legacy.putString("Specialty", "none");
        legacy.putInt("SelectedSlot", 5);
        legacy.putBoolean("PromotionTrialDCompleted", true);
        legacy.putBoolean("FirstPromotionClaimed", true);

        ListTag unlocked = new ListTag();
        unlocked.add(StringTag.valueOf(WindGustSpell.ID.toString()));
        unlocked.add(StringTag.valueOf(RiftSlashSpell.ID.toString()));
        unlocked.add(StringTag.valueOf(FlashStepSpell.ID.toString()));
        unlocked.add(StringTag.valueOf(VitalBreathSpell.ID.toString()));
        legacy.put("UnlockedSpells", unlocked);

        ListTag legacySixSlots = new ListTag();
        legacySixSlots.add(StringTag.valueOf(WindGustSpell.ID.toString()));
        legacySixSlots.add(StringTag.valueOf(RiftSlashSpell.ID.toString()));
        legacySixSlots.add(StringTag.valueOf(FlashStepSpell.ID.toString()));
        legacySixSlots.add(StringTag.valueOf(VitalBreathSpell.ID.toString()));
        legacySixSlots.add(StringTag.valueOf(StoneAegisSpell.ID.toString()));
        legacySixSlots.add(StringTag.valueOf(FrostRingSpell.ID.toString()));
        legacy.put("RadialSlots", legacySixSlots);

        CompoundTag clears = new CompoundTag();
        clears.putInt("grimoire:withered_forest", 2);
        clears.putInt("grimoire:silent_mine", 1);
        clears.putInt("grimoire:permafrost_wastes", 1);
        legacy.put("DungeonClears", clears);

        HunterProfile migrated = HunterProfile.fromNbt(legacy);
        assertEquals(HunterProfile.DATA_VERSION, migrated.getDataVersion());
        assertEquals(HunterRank.D, migrated.getRank());
        assertEquals(3, migrated.getDistinctClearedEDungeonCount());
        assertEquals(4, HunterProfile.CAST_SLOT_COUNT);
        assertEquals(WindGustSpell.ID, migrated.getCastSlot(0));
        assertEquals(RiftSlashSpell.ID, migrated.getCastSlot(1));
        assertEquals(FlashStepSpell.ID, migrated.getCastSlot(2));
        assertEquals(VitalBreathSpell.ID, migrated.getCastSlot(3));
        assertTrue(migrated.getSelectedSlot() >= 0 && migrated.getSelectedSlot() < 4, "Selected slot clamped to 0..3");
        // Spells from old slots 4 & 5 MUST remain unlocked!
        assertTrue(migrated.isSpellUnlocked(StoneAegisSpell.ID));
        assertTrue(migrated.isSpellUnlocked(FrostRingSpell.ID));
        // New v0.5.0 structures initialized cleanly
        assertEquals(AppearanceMode.MAGIC, migrated.getEquipment().getAppearanceMode());
        assertEquals(1, migrated.getMastery().getLevel(RiftSlashSpell.ID));
    }

    @Test
    @DisplayName("SpellMasteryData thresholds (0/100/250/500/800) and MagicEquipmentData cooldowns persist cleanly")
    void spellMasteryAndEquipmentCooldownPersistence() {
        SpellMasteryData mastery = new SpellMasteryData();
        assertEquals(1, mastery.getLevel(RiftSlashSpell.ID));
        mastery.addXp(RiftSlashSpell.ID, 100);
        assertEquals(2, mastery.getLevel(RiftSlashSpell.ID));
        mastery.addXp(RiftSlashSpell.ID, 150);
        assertEquals(3, mastery.getLevel(RiftSlashSpell.ID));
        mastery.addXp(RiftSlashSpell.ID, 250);
        assertEquals(4, mastery.getLevel(RiftSlashSpell.ID));
        mastery.addXp(RiftSlashSpell.ID, 999);
        assertEquals(5, mastery.getLevel(RiftSlashSpell.ID));
        assertEquals(800, mastery.getXp(RiftSlashSpell.ID), "XP capped at Lv.5 (800)");
        assertFalse(mastery.addXp(RiftSlashSpell.ID, 25), "Cannot exceed max mastery XP");

        SpellMasteryData loadedM = SpellMasteryData.fromNbt(mastery.toNbt());
        assertEquals(800, loadedM.getXp(RiftSlashSpell.ID));
        assertEquals(5, loadedM.getLevel(RiftSlashSpell.ID));

        MagicEquipmentData eq = new MagicEquipmentData();
        eq.setAppearanceMode(AppearanceMode.HIDDEN);
        eq.startPassiveCooldown("phase_shift", 1000L, 900);
        assertTrue(eq.isPassiveOnCooldown("phase_shift", 1500L));
        assertEquals(400, eq.getRemainingCooldownTicks("phase_shift", 1500L));
        // Appearance change MUST NOT clear cooldown!
        eq.setAppearanceMode(AppearanceMode.VANILLA);
        assertEquals(400, eq.getRemainingCooldownTicks("phase_shift", 1500L));

        MagicEquipmentData loadedEq = MagicEquipmentData.fromNbt(eq.toNbt());
        assertEquals(AppearanceMode.VANILLA, loadedEq.getAppearanceMode());
        assertEquals(400, loadedEq.getRemainingCooldownTicks("phase_shift", 1500L));
        assertFalse(loadedEq.isPassiveOnCooldown("phase_shift", 1900L));
    }

    @Test
    @DisplayName("SpellMasteryRules provide distinct archetype growth curves, Exchange catalog & Evolution roadmap")
    void spellMasteryGrowthExchangeAndRoadmap() {
        // Offensive vs Healing vs Shield vs Mobility distinct scaling
        assertTrue(com.grimoire.spell.SpellMasteryRules.resolveScaledDamage(RiftSlashSpell.ID, 10.0F, 5) > 15.0F);
        assertTrue(com.grimoire.spell.SpellMasteryRules.resolveScaledHeal(VitalBreathSpell.ID, 6.0F, 5) > 10.0F);
        assertTrue(com.grimoire.spell.SpellMasteryRules.resolveScaledShield(StoneAegisSpell.ID, 6.0F, 5) > 11.0F);
        assertTrue(com.grimoire.spell.SpellMasteryRules.resolveScaledRange(FlashStepSpell.ID, 5.0, 5) > 6.5);
        assertEquals(5, com.grimoire.spell.SpellMasteryRules.resolveScaledPierce(ThunderLanceSpell.ID, 3, 5));
        assertTrue(com.grimoire.spell.SpellMasteryRules.resolveScaledCooldownTicks(VitalBreathSpell.ID, 400, 5) < 320);

        // Exchange store & Space evolution tree
        assertTrue(com.grimoire.economy.ExchangeRegistry.getAll().size() >= 6);
        assertEquals(2, com.grimoire.economy.ExchangeRegistry.get("lesser_xp_crystal").crystalCost());
        assertEquals(HunterRank.D, com.grimoire.economy.ExchangeRegistry.get("intermediate_xp_crystal").requiredRank());

        var spaceChain = com.grimoire.spell.SpellEvolutionRegistry.getEvolutionChain(RiftSlashSpell.ID);
        assertEquals(5, spaceChain.size());
        assertFalse(spaceChain.get(2).implemented(), "C-B Void Fissure must be explicitly marked not implemented");
    }
}
