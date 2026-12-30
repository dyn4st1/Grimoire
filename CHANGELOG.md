# Changelog — Project Grimoire

## [0.5.0 UI & Voice Hotfix Candidate] — 2026-12-30
- Restored corrupt UTF-8 localization; corrected stale casting-control hints. Replaced synthetic chant recordings with human-recorded CC BY-SA 4.0 Japanese keyword clips. Full original on-screen chant text retained. Awaiting live acceptance; no public release yet.

## [0.5.0] — Age of Fallen Realms (Development Prototype / First Public Early Alpha)

### Added
- **Dual-Mode 4-Slot Mouse Casting & Auto-Hiding HUD (`GrimoireKeybinds`, `ClientCastingManager`, `TomeHud`, `SkillWheelScreen`)**:
  - Replaced `Alt+1..6` hotkeys with Normal Mode ↔ Casting Mode (`G` toggle).
  - Casting Mode cleanly intercepts vanilla mouse attack/mine/place/use so LMB / RMB / Mouse4 / Mouse5 cast Magic Slots 1–4 directly (all keys rebindable for keyboard/2-button mice).
  - Auto-hiding bottom-left HUD displays for 4 seconds on activity/peek (`H`) then fades into a minimal mode indicator pill (`NORM` / `CAST`), staying 100% opaque during active chants & release.
  - Safe `v0.4.1 -> v0.5.0` save migration converting 6 legacy slots to 4 cast slots without losing any unlocked spells or progress.
- **Independent 4-Slot Magic Equipment System & Decoupled 3D Appearance (`com.grimoire.equipment`, `MagicEquipmentModels`, `MagicEquipmentLayer`, `VanillaArmorAppearanceHandler`)**:
  - Pure Forge 4-slot independent magic gear (`Head`, `Torso`, `Legs`, `Feet`, zero Curios dependency) allowing simultaneous Vanilla Armor + Magic Equipment with balanced transient modifiers and `keepInventory`-aware death drops.
  - Three decoupled appearance modes (`VANILLA`, `MAGIC`, `HIDDEN`) leaving stats/passives/cooldowns 100% untouched.
  - Original sculpted 3D player models: horned `Ember Crown`, movement/jump/turn/casting-reactive draped flowing cloaks (`Rift Cloak`, `Voidphase Cloak`), full-silhouette `Stoneheart Armor` / `Heavy Crystal Chestplate`, Phase Shift translucent spatial shimmer + rotating geometric rings, and zero bulky 3D boot geometry.
  - 5 E-rank Magic Equipment pieces with server-persisted Overworld-time passive cooldowns (`Rift Cloak` zero-knockback triggering-hit nullification + 2.5s Phase Shift / 45s CD, `Stoneheart Armor` 6 HP shield on heavy hit / 30s CD, `Vital Boots` low-HP regen / 60s CD, `Thunderstride Boots` Flash Step Speed II, `Ember Crown` +15% Fire magic).
  - 2 D-rank Magic Equipment pieces (`Heavy Crystal Chestplate` +80% knockback resistance while shielded; `Voidphase Cloak` 3.0s Phase Shift / 35s CD sharing the `"phase_shift"` cooldown group with Rift Cloak) + D-rank Magic Weapon `Resonant Spellblade` (`#grimoire:magic_weapons`, +3.5 bonus arcane resonance damage, 100% power inside dungeons).
- **Dungeon Exclusive Economy, Exchange Store & Vanilla Equipment Suppression (`ExchangeRegistry`, `DungeonSuppressionHandler`, `ModItems`)**:
  - 15 E-rank exclusive dungeon materials + 3 D-rank materials/blueprint (`Vein Core`, `Gravity Crystal`, `Heavy Anchor Blueprint`) + 2 tier-scoped `MagicXpCrystalItem`s + 3 tactical potions (`Recovery`, `Ward`, `Amplification`), plus 10 crafting recipes & 11 loot tables.
  - Grimoire Material Exchange tab with atomic crystal deduction, rank gating, and Pending Rewards overflow safety.
  - Fallen Realm Vanilla Suppression (`DungeonSuppressionHandler`): suppresses uninfused vanilla weapons, bows, armor, toughness, and shield blocks to 25% inside dungeons without mutating item NBT while restoring 100% upon exit; Grimoire magic & `#grimoire:magic_weapons` stay 100% effective everywhere.
- **Spell Mastery, Evolution Codex & D-Rank Research (`SpellMasteryData`, `SpellMasteryRules`, `SpellEvolutionRegistry`, `SpellResearchRegistry`)**:
  - Independent Lv.1–Lv.5 spell proficiency (`0 / 100 / 250 / 500 / 800` XP) with distinct per-archetype growth curves and tier-enforced XP crystal infusion (casting at air never farms XP).
  - Interactive Spell Codex detail + evolution roadmap clearly distinguishing implemented spells vs future previews (`尚未实装 / Not Implemented`).
  - 3 research-unlocked D-rank spells with custom 3D world FX (`SpellEffectsRenderer`): **Rift Fault** (裂空·断层), **Gravity Anchor** (重锚), and **Crystal Bastion** (晶脉壁垒, mid-chant instant).
- **10 Original Registered Dungeon Entities (`ModEntities`, `GrimoireMobModels`, `GrimoireDMobModels`, `GrimoireMobRenderer`)**:
  - Replaced all E-rank disguised vanilla mobs with 5 original 3D registered entities: `Withered Treant`, `Rock Crystal Construct`, `Frost Crystal Hound`, `Ember Sentinel`, and `Thunder Wraith` (also upgraded E→D Promotion Trial).
  - Added 5 original D-rank Abyssal Vein entities: `Crystal Stalker`, `Arcanite Shardcaster`, `Gravity Warden`, destructible `Resonance Crystal Pillar`, and the 180 HP 2-phase D+ Boss **Heart of the Vein (`矿脉之心`)**.
- **First Complete D-Rank Mega-Dungeon Dimension — Abyssal Vein (`grimoire:abyssal_vein`, `AbyssalVeinBuilder`)**:
  - `448 × 96 × 72` six-zone subterranean cavern (Entry Camp, Abandoned Mining Deck + East/West ore/chest branches, Crystalbone Gorge, Gravity Anomaly Zone w/ periodic Low-G/Heavy-G pulses, Ancient Forge sanctuary, Heart of the Vein octagonal cathedral).
  - Phased multi-tick builder (`<= 4ms`/tick budget) preventing single-tick server freezes, plus real mineable `Abyssal Crystal Ore` and `Gravity Crystal Ore` with daily anti-reset-exploit tracking.
- **Original Japanese Chanting Voiceovers & Full Trilingual Localization (`SpellVoiceManager`, `ClientConfig`, `GrimoireConfigScreen`)**:
  - 9 original procedurally synthesized Japanese vocal-tract chant tracks (`voice_*.ogg`) synced to chant start with single-channel non-overlapping playback, strict stop on cancel/death/disconnect/pause, and independent toggle & volume controls.
  - Complete `zh_cn`, `en_us`, and `ja_jp` localization (`481` keys each, `0` missing keys).
- **GitHub Public-Release Readiness**: Added MIT `LICENSE`, `.gitignore`, updated `THIRD_PARTY_LICENSES.md`, `README.md`, `TESTING.md`, and `KNOWN_ISSUES.md`.

### Fixed (v0.4.1 Code-Review Bug Fixes)
1. **Exact Partial-Stack Reward Insertion (`HunterDataManager`)**: Measures exact `batch - stack.getCount()` remaining regardless of `Inventory.add()`'s boolean return value, preserving every leftover item in `pendingRewards`.
2. **Wave Mob Abnormal Removal Recovery (`DungeonInstance`)**: Tracks every wave mob's `MobSpec`, spawn coordinates, missing ticks, and recovery attempts; distinguishes genuine `LivingDeathEvent`, unloaded chunks, Peaceful mode, and abnormal removal without softlocking or falsely crediting kills.
3. **Arena Structure Versioning & Full Run Entity Purge (`DungeonArenaSavedData`, `DungeonBuilder`, `DungeonManager`)**: Added structure version & integrity verification plus full entity/projectile/item/XP orb cleanup between runs.
4. **Safe Return Landing & Non-Destructive Disconnect Recovery (`DungeonManager.findSafeLanding`)**: Validates world border, full `0.6×1.8` player AABB clearance, hazard/lava avoidance, solid floor support, neighborhood spiral search, and Overworld spawn fallback; no longer strips non-Grimoire status effects on reconnect.

### Changed
- Network protocol bumped `"5"` → `"6"` (`S2CPlayerEquipmentVisualPacket` with Phase Shift sync, `C2SOpenMagicEquipmentPacket`, `C2SSetAppearanceModePacket`, `C2SExchangeItemPacket`, `C2SApplySpellXpPacket`, `C2SResearchSpellPacket`).
- Preserved v0.4.1 complete backup (JAR, source ZIP, config, saves) under `..\backups\v0.4.1\`.

---

## [0.4.1] — E-Rank Survival Combat, Direct Hotkeys, Rewards & Promotion Trial

### Added
- **Six New Configurable Basic Spells (`com.grimoire.spell`)**:
  - **Flash Step (`grimoire:flash_step`)**: Instant 5m collision-swept spatial dash (`INTERRUPT_CHANT`), stops cleanly before solid walls/closed gates/hazards; auto-unlocks after completing Wind Gust & Rift Slash tutorials.
  - **Vital Breath (`grimoire:vital_breath`)**: Chanted 1.5s (30t) Life-attribute heal (+6 HP, 20s CD), unlocks on first clear of Withered Forest.
  - **Stone Aegis (`grimoire:stone_aegis`)**: Instant (`ALLOW_DURING_CHANT`) non-stacking 6-HP temporary barrier (5s duration, 12s CD) usable **mid-chant without cancelling/resetting active chants**, unlocks on first clear of Silent Mine.
  - **Frost Ring (`grimoire:frost_ring`)**: Chanted 1.0s (20t) 4m wall-occluded Water AoE (4 dmg + 4s Slowness II, 8s CD), unlocks on first clear of Permafrost Wastes.
  - **Ember Sigil (`grimoire:ember_sigil`)**: Chanted 1.0s (20t) 4s persistent ground Fire sigil (2 dmg/s, zero fire spread / block destruction, 8s CD), unlocks on first clear of Amber Ancient City.
  - **Thunder Lance (`grimoire:thunder_lance`)**: Chanted 0.8s (16t) 20m linear Lightning bolt (8 dmg, pierces up to 3 enemies, stops strictly at solid walls, 5s CD), unlocks on first clear of Shattered Sky.
- **Universal Trilingual Incantation System (`SpellIncantation`)**:
  - Segmented ZH / JA / EN verses for all 5 basic `CHANTED` spells synced to cast progress above the bottom-left Tome HUD, vanishing cleanly on cancel; World Severance preserves its exact V0.3.0 4-line cinema.
- **Direct Skill Bar Hotkeys (`Alt+1`..`Alt+6`) & Safe Multi-Skill Concurrency (`CastingManager`, `ActiveSpellEffectManager`, `GrimoireKeybinds`)**:
  - Six customizable direct-cast hotkeys (`Alt+1`..`Alt+6`) firing or holding slots without opening the wheel or conflicting with vanilla `1..6` hotbar.
  - Clean separation of active chant lifecycle (max 1 locked session), `InstantBehavior` concurrency (`ALLOW_DURING_CHANT` / `INTERRUPT_CHANT` / `BLOCK_DURING_CHANT`), and independent persistent effects (Stone Aegis & Ember Sigil zones).
- **Rebalanced E → D Promotion & Promotion Trial (`PromotionRule`, `DungeonRegistry.PROMOTION_TRIAL_E_TO_D`)**:
  - Replaced single-clear promotion with an extensible `PromotionRule` contract: **>= 3 DISTINCT E-rank dungeons** (repeats of the same dungeon do NOT count as distinct) -> unlocks **E → D Promotion Trial** (Shattered Sky sanctum with coordinated waves + enhanced Sky Arbiter Boss) -> formal Rank D promotion in Grimoire.
  - Added 1.0s telegraphed dodgeable Boss specials (`ModSounds.BOSS_WARNING` + glowing + action-bar warning) and frontline+ranged wave synergy.
- **Dungeon Reward Profiles, Settlement Screen & Fallen Realm Crystal (`DungeonRewardProfile`, `DungeonResultScreen`, `grimoire:fallen_realm_crystal`)**:
  - Data-driven first-clear & repeat-clear XP, spell unlock, and item rewards (including new `grimoire:fallen_realm_crystal` item with custom 16×16 faceted sprite).
  - Pre-entry dungeon intel & rewards preview in Grimoire Book + concise post-clear `DungeonResultScreen`.
  - Strict idempotent first-clear claim tracking (`claimedFirstClearDungeons`) + persistent inventory-overflow queue (`pendingRewards`) so full inventories never lose earned loot and repeat claims never duplicate items.
- **Seven Original Synthesized Audio Assets**: `flash_step.ogg`, `vital_breath.ogg`, `stone_aegis.ogg`, `frost_ring.ogg`, `ember_sigil.ogg`, `thunder_lance.ogg`, `boss_warning.ogg` (21 total `grimoire:*` sound events).

### Fixed (V0.4.0 Audit Fixes)
1. **Authentic Boss Death Only**: Fixed abnormal entity unload/discard triggering dungeon completion; victory now fires exclusively from Forge's `LivingDeathEvent`, missing/unloaded Bosses are cleanly recovered, and minion cleanup snapshots entities before discarding without cutting off Boss death animations.
2. **Fast Incremental Arena Reuse (`DungeonArenaSavedData` + `DungeonBuilder.resetDynamicElements`)**: Repeat dungeon entries skip full architecture rebuilds and perform a `<2ms` local reset of gates, altar, fragile props, and braziers while touching corridor chunks so entity sections remain immediately accessible.
3. **Safe Return & Disconnect Recovery**: Overworld return loads the destination chunk and verifies 2-block breathable clearance; mid-dungeon disconnects recover cleanly to saved Overworld coordinates on reconnect.
4. **Solid Wall Occlusion (`SpellOcclusionHelper`)**: Added solid-wall occlusion to **Wind Gust**, **Rift Slash** (passes fragile foliage/cobwebs, stops strictly at solid blocks), **Frost Ring**, and **Thunder Lance**.
5. **Responsive GUI & HUD Scaling**: Refactored `GrimoireBookScreen` (paginated 9-spell view + dynamic dimensions), `SkillWheelScreen` (clamped radius), and `TomeHud` (automatic upward hotbar-clearance shift on narrow/high-scale screens + compact 6-slot cooldown strip + Stone Aegis bar).

### Changed
- Network protocol bumped `"4"` -> `"5"` (`C2SStartCastingPacket` direct slot validation, `S2CInstantCastPacket`, `S2CDungeonResultPacket`, `C2SEnterPromotionTrialPacket`, `C2SClaimPendingRewardsPacket`).
- Chapter 1 expanded to 8 guidance quests (`QuestId`).
- Preserved V0.4.0 rollback archive cleanly under `..\backups\v0.4.0\`.

---

## [0.4.0] — Age of Fallen Realms (First Survival Gameplay Test Version)
- Hunter Rank E..S structure, Grimoire Management Center, 6-slot Skill Wheel, Wind Gust & Rift Slash, and 5 custom E-rank dungeon dimensions.

---

## [0.3.0] — World Severance Execution & Full-Scene Plane Overhaul
- Execution-grade `world_severance_execution` DamageType, full-view-distance chunk-section plane severing, 3.50s 5-stage zero-FOV-zoom choreography, and trilingual incantation config screen.
