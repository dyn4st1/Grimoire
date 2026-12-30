# Known Issues & Roadmap Limitations — Project Grimoire v0.5.0

This file transparently documents current limitations, deliberate scope boundaries, and known edge cases in the v0.5.0 Early Alpha.

## Public playtest feedback (quality and open fixes)
- Spell wind-up, animation, impact, geometry and destruction feedback need substantial improvement.
- Creature and item art, animations, specialized creature AI, and boss mechanics are prototypes.
- Dungeon environments require independent terrain generation, resources, ecologies, ruins and exploration.
- Progression and equipment reward incentives are not polished.
- Current human-recorded keyword clips sound disconnected and dictionary-like, without coherent line delivery or emotional dynamics; full performed original voice lines are planned.
- Code review identified arena integrity recovery, failed wave respawn/clear, and projectile equipment-suppression edge cases requiring future fixes. Loading performance and shader/multiplayer compatibility remain unverified in a comprehensive real-world test.

## Current Scope Boundaries (Intentional for v0.5.0)
1. **Single-Player Dungeon Arena Architecture**:
   - Each Fallen Realm dimension currently hosts one active dungeon instance at a time. Concurrent multi-party per-instance dungeon isolation on dedicated multiplayer servers is planned for a later milestone.
2. **Progression Ceiling (`E → D`)**:
   - Hunter ranks `C`, `B`, `A`, `S`, and Divinity progression paths are structurally modeled in `HunterRank` and previewed in the Spell Codex (`尚未实装 / Not Implemented`), while active Survival progression covers `Rank E` through `Rank D` (`Abyssal Vein`).
   - `World Severance` (断界) remains locked in Survival and accessible in Creative mode for testing.
3. **Japanese Chanting Voiceovers (hotfix candidate)**:
   - Nine synthesized voice assets were replaced by short edited human-recorded Japanese keyword invocations, licensed CC BY-SA 4.0. These are not word-for-word readings of the original displayed chants. See THIRD_PARTY_LICENSES.md; dedicated recordings and in-game acceptance are still pending.
4. **Magic Equipment Legs Slot**:
   - All 4 independent Magic Equipment slots (`Head`, `Torso`, `Legs`, `Feet`) and their data/menu/rendering hooks are fully implemented, though v0.5.0 ships gear for `Head`, `Torso`, and `Feet` first (dedicated `Legs` pieces arrive in future D/C-rank updates).

## Technical Notes & Edge Cases
1. **Oculus + Complementary Reimagined Shader Compatibility**:
   - All custom 3D entities (`GrimoireMobRenderer`), 3D player magic gear (`MagicEquipmentLayer`), Phase Shift silhouette shimmer, and 3D spell effects (`SpellEffectsRenderer`) use standard Forge/Vanilla `RenderType`s and `AFTER_TRANSLUCENT_BLOCKS` hooks without ever disabling player shaders.
   - Live interactive shader visual verification inside the PCL `Oculus + Embeddium + Complementary Reimagined` instance should be visually checked by the project lead during survival testing (automated `runClient` verified vanilla OpenGL 4.6 RTX 5060 startup and GLSL compilation).
2. **Vanilla Armor Visual Hiding with Third-Party Cosmetic Mods**:
   - `VanillaArmorAppearanceHandler` hides vanilla armor models in `MAGIC` and `HIDDEN` modes via `RenderPlayerEvent.Pre/Post`. Mods that completely replace `PlayerRenderer` armor layers outside standard Forge `HumanoidArmorLayer` conventions may require additional compatibility hooks in future releases.
3. **First-Time Abyssal Vein Streaming**:
   - Entering `Abyssal Vein` for the very first time builds the Entry Camp (`Z = 0..48`) synchronously and streams the remaining 400 blocks (`Z = 48..448`) across ~50–65 server ticks (`<= 4ms`/tick budget). Running immediately at extreme speed (e.g. Creative flight) before the first 3 seconds finish may briefly catch up to the build frontier; normal Survival walking arrives long after construction finishes.
4. **Mineable Abyssal Crystal Ore Regeneration**:
   - To prevent exit/re-enter infinite ore farming, mined `Abyssal Crystal Ore` and `Gravity Crystal Ore` blocks only regenerate when at least 1 in-game Overworld day (`24,000` ticks) has passed since the last ore refresh.
