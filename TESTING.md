# Testing & Verification Report — Project Grimoire v0.5.0

This document strictly distinguishes **automated executed tests**, **real-GPU dev client startup checks**, and **manual in-game survival/shader playtesting**. No unexecuted test is claimed as passed.

---

## 1. Automated Unit Tests (JUnit 5 — Executed & PASSED: 23 / 23)

Command: `.\gradlew.bat test --no-daemon`

| Test Suite | Tests | Status | Verified Behavior |
| --- | --- | --- | --- |
| `SpellTimelineAndStateTest` | 4 | **PASSED** | 3.5s (70-tick) pre-release ritual timeline, stable READY hold, single-release idempotency, strictly zero FOV zoom, post-release directional displacement/recovery, trilingual ZH/JA/EN verses |
| `TomeTimingTest` | 2 | **PASSED** | 70-tick release window & monotonic 4-line verse reveal |
| `HunterProfileAndProgressionTest` | 7 | **PASSED** | Rank E awakening, 3 distinct E-rank dungeons + Promotion Trial rule (repeats rejected), all 12 spells + concurrency policies, Spell Mastery thresholds (`0/100/250/500/800`) & custom growth curves, Exchange catalog & Codex roadmap, `v0.4.1 -> v0.5.0` 6-to-4 slot save migration, idempotent first-clear claims & NBT round-trip |
| `SeveranceGeometryTest` | 10 | **PASSED** | All 4 cutting angles, camera-local orthonormal basis including `-90°/+90°` pitch singularities, full-view-distance `Y=-60..300` chunk-section plane voxelizer matching SAT reference with 100% precision/recall & zero duplicates, entity AABB intersection |

---

## 2. Automated Forge Server GameTests (`runGameTestServer` — Executed & PASSED: 11 / 11)

Command: `.\gradlew.bat runGameTestServer --no-daemon` (Forge 47.4.32, Minecraft 1.20.1)

| Batch / Test | Status | Verified Behavior |
| --- | --- | --- |
| `grimoire_registry` | **PASSED** | Mod item/spell/sound/entity registration integrity |
| `grimoire_vertical` | **PASSED** | World Severance permanent vertical 3D mountain slicing & bedrock/BlockEntity protection |
| `grimoire_diagonal` | **PASSED** | World Severance diagonal slab continuity & orphan-free slicing |
| `grimoire_longrange` | **PASSED** | Dynamic long-range full-view-distance slicing across loaded chunks |
| `grimoire_execution` | **PASSED** | World Severance execution damage, Creative/Spectator/self immunity, multi-part boss handling |
| `grimoire_v41_spells` | **PASSED** | All 8 E-rank spells, wall occlusion for Wind Gust / Rift Slash / Thunder Lance, mid-chant Stone Aegis, Flash Step chant interrupt, zero fire spread on Ember Sigil, Creative World Severance |
| `grimoire_v41_dungeons` | **PASSED** | All 5 E-rank dimensions, genuine `LivingDeathEvent` wave & boss kills (discard != victory), 3 distinct E-dungeon requirement, E→D Promotion Trial with original custom mobs, voluntary return |
| `grimoire_v5_stage_a` | **PASSED** | Exact partial-stack reward overflow insertion (empty/partial/full/consecutive claims), safe return landing avoiding lava pits, abnormal wave-mob vanish recovery without deadlock |
| `grimoire_v5_stage_b` | **PASSED** | Exchange store atomic deduction & rank gating, Spell Mastery XP infusion & tier enforcement, Dungeon 25% vanilla armor/toughness/melee suppression with zero NBT mutation, 100% magic spell power inside dungeon, 100% restoration on exit |
| `grimoire_v50_stage_c` | **PASSED** | All 5 original E-rank custom entities spawning & authentic death, simultaneous Vanilla + Magic Equipment stacking, `VANILLA`/`MAGIC`/`HIDDEN` zero-stat-change guarantee, Rift Cloak zero-knockback triggering-hit nullification + Phase Shift + unequip cooldown persistence, Stoneheart Armor shield, Vital Boots regen, Thunderstride Boots Flash Step Speed II, Ember Crown +15% Fire dmg |
| `grimoire_v50_stage_d` | **PASSED** | Survival Rank D gate on `grimoire:abyssal_vein`, multi-tick phased 448-block generation, mineable `gravity_crystal_ore` with same-day anti-reset-exploit, Mining Deck + Crystalbone Gorge + Gravity Elite waves, `Resonant Spellblade` unsuppressed dungeon melee + bonus magic damage, `Heart of the Vein` Phase 1 3-Pillar 80% DR → shattering 3 pillars → Phase 2 full damage → authentic kill & first-clear rewards (`12` crystals, `Heavy Anchor Blueprint`, `2` Vein Cores), D-rank spell research (`Gravity Anchor`), E-crystal tier rejection vs D-crystal Lv.2 upgrade, `Crystal Bastion` + `Heavy Crystal Chestplate` +0.80 KB resistance, `Voidphase Cloak` shared `"phase_shift"` cooldown with `Rift Cloak` |

---

## 3. Real-GPU Dev Client Verification (`runClient` — Executed & PASSED)

Hardware: **AMD Ryzen 9 9555HX · NVIDIA GeForce RTX 5060 Laptop GPU (OpenGL 4.6.0, NVIDIA 610.88) · Windows 11**

Verified in `run/logs/latest.log`:
- `Project Grimoire v0.5.0 (Age of Fallen Realms) registered.`
- All 10 custom entity 3D `LayerDefinition`s and 3 custom player Magic Equipment models (`CrownModel`, `CloakModel`, `FullArmorModel`) + `MagicEquipmentLayer` baked and attached to both `"default"` and `"slim"` player skins with **0 errors**.
- Texture atlas built cleanly (`1024x1024x4 blocks.png-atlas`) with **0 missing Grimoire textures or item/block models**.
- Sound engine started cleanly with **0 missing Grimoire sound events** (all 30 OGG assets including all 9 `voice_*.ogg` Japanese chant tracks verified present).
- World Severance GLSL post-processing shader compiled cleanly (`Loaded World Severance GLSL post-processing shader.`).
- All 10 crafting recipes & 11 loot tables parsed with **0 JSON/registry errors**.
- Trilingual localization audit confirmed `481` keys each in `zh_cn.json`, `en_us.json`, and `ja_jp.json` with **0 missing keys**.

---

## 4. Manual In-Game Survival & Shader Checklist (For Project Lead Acceptance in PCL)

The following interactive visual/subjective checks require live human playtesting inside the installed PCL (`Oculus + Embeddium + Complementary Reimagined`) instance and are **not** claimed as automated-verified:

- [ ] Subjective feel of `G` Normal ↔ Casting Mode mouse-casting flow & LMB/RMB/Mouse4/Mouse5 feel in live Survival combat.
- [ ] Visual inspection of `Ember Crown`, flowing `Rift Cloak` / `Voidphase Cloak` movement/casting sway, `Stoneheart Armor` / `Heavy Crystal Chestplate` full-silhouette models, and Phase Shift translucency in both First-Person and Third-Person (`F5`), with **Oculus + Complementary Reimagined ON and OFF**.
- [ ] Visual readability and lighting of **Abyssal Vein** (Entry Camp, Mining Deck branches, Crystalbone Gorge spires, Gravity Anomaly Zone, Ancient Forge, Heart of the Vein cathedral) with shaders **ON and OFF**.
- [ ] Subjective pacing and audio balance of the 9 human-recorded Japanese keyword invocations (hotfix candidate) alongside ambient audio ducking (`Mods -> Grimoire -> Config`).
- [ ] Multi-GUI-scale layout check (`Auto`, `2`, `3`, `4`) for `TomeHud`, `SkillWheelScreen`, `GrimoireBookScreen`, and `MagicEquipmentScreen`.
