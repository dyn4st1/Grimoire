# Grimoire · 陨界纪元

**Age of Fallen Realms**

Minecraft Java 1.20.1 · Forge 47.4.32 · **v0.5.0 Early Alpha**

一款以魔法、猎人成长与异界地下城为核心的原创暗黑奇幻冒险模组。

An original dark-fantasy Minecraft mod about magic, hunter progression, and the exploration of fallen realms.

> **开发状态 / Development status**
>
> v0.5.0 是首次公开的技术原型（Early Alpha）。我们目前完成的是可供体验的基础游玩框架，而不是经过完整打磨的冒险模组。法术特效、施法动画、语音、怪物和物品模型、地下城环境与养成节奏都仍处于早期开发阶段，欢迎真实游玩反馈。
>
> v0.5.0 is our first public technical prototype, not a polished or feature-complete adventure experience. It establishes a playable foundation; spell effects, casting animation, voice acting, creature and item assets, dungeon environments, and progression are all subject to substantial redesign. Playtest feedback is welcome.

## 中文

### 世界观

陨落世界的残片潜伏于常人无法察觉的维度之中。觉醒者被称为猎人，他们通过一部与自身绑定的魔典掌握魔法、进入地下城、收集异界资源，并逐步提升位阶。长远目标是从 E 级猎人成长至 S 级，再探索能够干涉世界规则的神性魔法。

我们希望每个魔法都具备独立的施法过程、视觉表现和世界交互，而不只是普通伤害加粒子。地下城未来应成为可以探索、采集、战斗的独立小世界，而非单纯的闯关房间。

### 当前可体验内容

- **魔典与施法**：四个快捷施法槽、瞬发与吟唱魔法、施法模式、魔法研究和熟练度；中、英、日三语界面与咒词。
- **猎人成长**：E–D 位阶的初步晋升、材料收集、兑换与合成系统。
- **地下城原型**：多个 E 级遭遇关卡及 D 级「深渊矿脉」原型，初步自定义怪物与 Boss 战斗。
- **独立魔装**：不占据原版护甲槽的装备栏、外观切换和装备被动；部分素材与模型仍是占位设计。
- **断界**：作为高阶禁术的实验性魔法，目前可在创造模式测试，尚未作为生存进度中的正常解锁内容。

### 尚未达到正式品质

| 系统 | 当前状态与后续重点 |
|---|---|
| 战斗 | 大部分低阶魔法尚缺少独立前摇、法术实体、真实感与环境破坏反馈；重构表现与世界交互。 |
| 生物 | 模型、动画和 AI 仍处于原型阶段；提高每种生物的品质、专属技能及 Boss 机制。 |
| 地下城 | 现有布局偏线性遭遇关卡，并非完整异界生态；未来建设独立地貌、矿物、材料、遗迹、生物与探索路线。 |
| 养成 | 初步数值、兑换和装备激励尚不成熟；需要验证长期成长的动力与平衡。 |
| 物品与装备 | 部分制作简陋，计划重做贴图、模型、动画和魔法被动表现。 |
| 吟唱配音 | 目前为真人日语词汇录音的拼接短咒，发音可辨但不够连贯、缺乏表演与声线起伏；未来替换为完整原创台词录音。可在配置中关闭独立吟唱语音。 |

除品质问题之外，地图重建、怪物波次恢复、部分装备压制、加载卡顿等边界情况仍需修复和测试。见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md)。建议使用新测试存档或备份已有存档。

### 下一阶段

接下来的工作优先打磨少量代表性魔法、原创生物与一个完整地下城维度，而不是单纯增加数量。随后精修装备、语音和养成体验，并根据玩家的实际反馈继续扩展 E–S 以及更高位阶的内容。

## English

### Vision

Hidden beyond ordinary perception are dimensions formed from the fragments of fallen worlds. Awakened hunters learn magic through a bound grimoire, explore those realms, gather resources, and advance through the hunter ranks. Beyond S-rank, the long-term vision involves divine magic capable of altering the rules of reality.

We aim to give each spell its own cast sequence, visual identity and meaningful interaction with the world. Dungeons are intended to become explorable realms with distinctive terrain, resources, creatures and lore, rather than a sequence of combat rooms.

### Playable foundation

- Bound grimoire, four-slot casting, instant and chanted spells, mastery and research, and localized Chinese/English/Japanese text.
- Initial E-to-D hunter progression, dungeon rewards, crafting and exchange.
- Several experimental E-ranked encounters and the D-rank Abyssal Vein prototype, with preliminary custom creatures and boss mechanics.
- Separate magic equipment slots, appearance options and passive abilities.
- World Severance, an experimental forbidden spell available in Creative mode for testing, not a normal Survival unlock.

### Known quality limitations

| System | Current status and development priority |
|---|---|
| Combat | Most spells lack distinctive animated wind-ups, polished spell geometry, impact feedback and world interaction. |
| Creatures | Models, textures, animation, AI and boss mechanics are preliminary; dedicated abilities and richer encounters are planned. |
| Dungeons | Current encounter layouts are prototypes rather than fully realized dimensions with unique terrain, ores, ecologies and exploration. |
| Progression | Mastery, balance, reward incentives and economy need extensive playtesting and refinement. |
| Items & equipment | Assets and passive effects are early iterations, not finished visual designs. |
| Chant voice | Temporary edited human vocabulary recordings do not have continuous performed dialogue, natural pacing or emotional delivery; original full-line voice acting is planned. The voice option is optional. |

Known functional edge cases remain, including arena recovery, wave completion, equipment suppression and first-entry performance. See [KNOWN_ISSUES.md](KNOWN_ISSUES.md). Use a new test world or back up your saves.

### Next steps

Prioritize quality over content volume: polish representative spells and creatures, rebuild an explorable dungeon realm, improve equipment and voice performance, and refine the progression loop based on actual player feedback.

## 安装 / Installation

1. 安装 / Install Minecraft Java Edition **1.20.1** with **Forge 47.4.32**.
2. 从 Releases 获取 / Download `grimoire-0.5.0.jar` from the Releases section and place it in the instance's `mods/` directory.
3. 备份存档或使用新测试世界 / Back up existing saves or use a new test world. No mandatory third-party mod dependencies are intended.

光影、多人模式及其他大型模组的兼容性尚未全面验证。Shader, multiplayer and modpack compatibility are not guaranteed.

## 默认操作 / Default controls

| Key | 操作 / Action |
|---|---|
| B | 打开魔典 / Open grimoire |
| G | 普通/施法形态切换 / Toggle casting mode |
| LMB / RMB / Mouse4 / Mouse5 | 施法形态下释放槽位 1–4 / Cast slots 1–4 |
| R（长按 / hold） | 技能轮盘 / Spell wheel |
| K | 独立魔装栏 / Magic equipment |
| V | 切换空间斩方向 / Cycle spatial slash angle |
| H | 显示魔法 HUD / Peek HUD |

## Build from source / 从源码构建

Requires JDK 17. On Windows: `.\gradlew.bat build`. On Linux/macOS: `./gradlew build`. The generated JAR is in `build/libs/`.

## Feedback / 反馈

欢迎在 GitHub Issues 分享 Bug、录屏和真实体验。尤其希望听到关于战斗质感、怪物设计、地下城探索、配音、装备吸引力与晋升节奏的意见。报告问题时可附 Minecraft/Forge 版本、复现步骤及必要日志；请先移除日志中的个人信息。

Please use GitHub Issues for bugs, recordings and constructive playtest feedback. We especially welcome suggestions on combat feel, creature quality, exploration, audio, rewards and progression pacing. Include reproduction steps and your game/Forge versions where relevant; redact private information from logs.

## License / 授权

Project code and original assets: [MIT](LICENSE). Selected human-recorded Japanese voice assets and adaptations: **CC BY-SA 4.0**, attributed to Tofugu and WaniKani. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and the bundled license. Third-party mods, Minecraft files and launcher files are not included.

项目代码及原创素材采用 MIT；选用的真人日语录音及改编文件采用 CC BY-SA 4.0，署名 Tofugu 与 WaniKani。项目不包含其他模组、Minecraft 安装文件或启动器。

More: [Release notes](RELEASE_NOTES.md) · [Changelog](CHANGELOG.md) · [Known issues](KNOWN_ISSUES.md) · [Testing](TESTING.md)
