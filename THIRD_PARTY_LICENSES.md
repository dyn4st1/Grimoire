# Third-Party Licenses & Asset Provenance — Project Grimoire v0.5.0 voice/UI hotfix

The mod's original code, models, visual assets and non-voice procedural sound effects retain the project's MIT license. The voice recordings below are a separate collection of third-party audio under CC BY-SA 4.0, **not MIT**.

## Japanese voice recordings

Source: [Japanese Vocabulary Pronunciation Audio](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio), by [Tofugu](https://www.tofugu.com/) and [WaniKani](https://www.wanikani.com/). The original dataset includes male and female Japanese speakers. This hotfix selects lower-pitched human recordings (estimated from the audio, not an externally verified speaker identity). The replaced voice assets are edited word recordings, not performed readings of the complete original chants.

License: [Creative Commons Attribution-ShareAlike 4.0 International](https://creativecommons.org/licenses/by-sa/4.0/). The complete license is packaged at `assets/grimoire/CC-BY-SA-4.0.txt`. The adaptation (silence trimming, word concatenation, pacing adjustment, high-pass filtering, level normalization and Vorbis re-encoding) is distributed under CC BY-SA 4.0. No rights in the speakers' identities or endorsements are implied.

| Output | Spoken Japanese keywords | Original recordings |
|---|---|---|
| `voice_rift_slash.ogg` | 空間 | [空間](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E7%A9%BA%E9%96%93%E3%80%90%E3%81%8F%E3%81%86%E3%81%8B%E3%82%93%E3%80%91.ogg) |
| `voice_vital_breath.ogg` | 命 / 光 | [命](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%91%BD%E3%80%90%E3%81%84%E3%81%AE%E3%81%A1%E3%80%91.ogg), [光](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%85%89%E3%80%90%E3%81%B2%E3%81%8B%E3%82%8A%E3%80%91.ogg) |
| `voice_frost_ring.ogg` | 氷 | [氷](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E6%B0%B7%E3%80%90%E3%81%93%E3%81%8A%E3%82%8A%E3%80%91.ogg) |
| `voice_ember_sigil.ogg` | 火 / 熱 | [火](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E7%81%AB%E3%80%90%E3%81%B2%E3%80%91.ogg), [熱](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E7%86%B1%E3%80%90%E3%81%AD%E3%81%A4%E3%80%91.ogg) |
| `voice_thunder_lance.ogg` | 電気 | [電気](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E9%9B%BB%E6%B0%97%E3%80%90%E3%81%A7%E3%82%93%E3%81%8D%E3%80%91.ogg) |
| `voice_rift_fault.ogg` | 空間 / 切る | [空間](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E7%A9%BA%E9%96%93%E3%80%90%E3%81%8F%E3%81%86%E3%81%8B%E3%82%93%E3%80%91.ogg), [切る](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%88%87%E3%82%8B%E3%80%90%E3%81%8D%E3%82%8B%E3%80%91.ogg) |
| `voice_gravity_anchor.ogg` | 力 / 引く | [力](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%8A%9B%E3%80%90%E3%81%A1%E3%81%8B%E3%82%89%E3%80%91.ogg), [引く](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%BC%95%E3%81%8F%E3%80%90%E3%81%B2%E3%81%8F%E3%80%91.ogg) |
| `voice_crystal_bastion.ogg` | 岩 | [岩](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%B2%A9%E3%80%90%E3%81%84%E3%82%8F%E3%80%91.ogg) |
| `voice_world_severance.ogg` | 銀 / 世界 / 運命 / 切る | [銀](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E9%8A%80%E3%80%90%E3%81%8E%E3%82%93%E3%80%91.ogg), [世界](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E4%B8%96%E7%95%8C%E3%80%90%E3%81%9B%E3%81%8B%E3%81%84%E3%80%91.ogg), [運命](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E9%81%8B%E5%91%BD%E3%80%90%E3%81%86%E3%82%93%E3%82%81%E3%81%84%E3%80%91.ogg), [切る](https://github.com/tofugu/japanese-vocabulary-pronunciation-audio/blob/master/lib/ogg/%E5%88%87%E3%82%8B%E3%80%90%E3%81%8D%E3%82%8B%E3%80%91.ogg) |

These clips are optional, can be overridden by a resource pack, and do not modify spell mechanics. Credits and license are embedded in the JAR. Do not list these files as original MIT/CC0 audio or reshare without the attribution and applicable license.

## Other original assets and platform dependencies

- Original textures, models, GLSL, JSON, gameplay Java code and procedural **non-voice** sound effects: Project Grimoire, MIT.
- Minecraft Forge 47.4.32 for 1.20.1: LGPL-2.1 (external runtime loader, not bundled).
- JUnit 5 (Jupiter): EPL 2.0 (test dependency, not bundled).
- Gradle Wrapper: Apache License 2.0.

