# Grimoire v0.5.0 — First Public Early Alpha / 首次公开技术原型

This is the first public **Early Alpha** of Grimoire (陨界纪元), built for Minecraft Java 1.20.1 / Forge 47.4.32. It is an invitation to test the core experience and influence the future design, not a feature-complete or polished adventure mod.

这是《陨界纪元》的首次公开技术原型，适用于 Minecraft Java 1.20.1 / Forge 47.4.32。发布的目的是邀请朋友和玩家体验基础玩法、提供反馈，并共同决定后续发展方向，而非宣称模组已经完成。

## What exists / 已实装框架
- Bound Grimoire, mouse-based four-slot casting, casting mode, basic instant and chanted spells, spell research/mastery, and a trilingual UI.
- Hunter progression from E to D, experimental dungeon encounters, material drops, exchange/crafting, separate magic equipment slots and passive effects.
- D-rank Abyssal Vein encounter prototype, preliminary custom creatures, boss phases, and equipment assets.
- World Severance: experimental high-tier spell available in Creative for testing; not a normal Survival unlock.
- UI/voice hotfix: corrected corrupted language resources and replaced unintelligible procedural vocals with licensed human-recorded Japanese vocabulary clips.

## Important limitations / 重要说明
- Spell visuals, wind-ups, animations, destruction feedback and world interaction are **not polished**; most basic spells use placeholder effects.
- Creatures, bosses, items and equipment are preliminary models/mechanics, not final artwork or fully featured combat encounters.
- The E and D dungeons are **encounter-layout prototypes**, not finished independent worlds with distinctive generated terrain, ecologies, ores and exploration.
- Progression, balance, economy and equipment incentives need substantial tuning and redesign. Current content is limited to E–D.
- Current chant audio is stitched from real vocabulary recordings; it lacks natural continuous phrasing, acting, and emotional dynamics. It is temporary, not studio voice acting. The separate chant voice option can be disabled.
- Known logic and performance edge cases remain; incomplete arena recovery and wave handling, projectile damage suppression, first-entry build delays, and shader/multiplayer compatibility need further testing.

## 下一阶段 / Next development priorities
Improve the quality of a small number of spells and creatures first, then rebuild dungeon dimensions as explorable environments. Replace the temporary chant voice with properly performed original lines, refine equipment presentation, and rebalance the long-term progression loop based on real playtest feedback.

优先打磨少量代表性魔法与原创生物，重构真正可探索的地下城维度；逐步替换临时配音，提升装备美术与养成价值，再根据真实游玩反馈扩展内容。

## Installation / 安装
1. Use Minecraft Java **1.20.1** with Forge **47.4.32**.
2. Put `grimoire-0.5.0.jar` into the instance's `mods` directory. No mandatory external mods.
3. Use a new disposable world or back up an existing world. Do not rely on this prototype for an irreplaceable save.

The original code and original assets are MIT; selected voice files are CC BY-SA 4.0. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
