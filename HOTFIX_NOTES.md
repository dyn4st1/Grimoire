# Grimoire 0.5.0 — UI & Japanese voice candidate / 热修复候选版

## 修复
- 修复三个语言资源文件中错误的 GBK→UTF-8 二次编码：补全 179 个新增条目与 4 个施法槽条目，修正英文的乱码符号。
- 修正仍显示 Alt+数字的旧控制提示；G 切换施法形态，四个鼠标槽可重绑。
- 替换九个不可辨识的音素合成语音为真人日语词汇录音。按原施法时长裁剪静音、拼接关键词和做音量标准化；未更改施法时长、伤害或逻辑。
- 原创完整咒词依旧显示在屏幕上。真人录音是临时短咒，并非逐字朗诵该咒词，也不是动画角色的台词。
- 录音与衍生版本为 CC BY-SA 4.0；其余项目代码与原创资源保留原许可证。见 THIRD_PARTY_LICENSES.md。

## Fixed
- Restored all affected Simplified Chinese, Japanese and English language entries as UTF-8 without a BOM; all three locales contain 481 matching translation keys.
- Updated legacy Alt+number tooltips to reflect the current G/casting-mode controls.
- Replaced all nine synthesized chant voice files with edited human-recorded Japanese vocabulary invocations. Full original on-screen chant text and all game mechanics are unchanged.
- The new clips are short thematic keyword invocations, not a bespoke full-chant recording. Attributions and the CC BY-SA 4.0 license are packaged with the mod.

## Acceptance / 验收（尚需游戏实测）
- 三种游戏语言下检查魔典、装备、兑换、技能研究、Boss 提示及按键设置，确保没有乱码或未解析的翻译键。
- 检查裂空、生息、霜环、烬印、雷矢、裂空·断层、重锚和断界的语音是否清晰，播放是否在蓄力结束之前、是否能够中断。晶脉壁垒是瞬发技能；应确认不会打断其他长吟唱。
- 检查断界的原有动画与音效、配音开关、音量设置及多人环境的声音行为。
- 本次仅验证资源结构、占位符、OGG 解码及 JAR 内容一致性；尚未在 PCL 实际游玩，未重新运行 Forge 游戏测试。
