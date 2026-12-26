# INSTALL.md — Mage Arena S08 (Thunderbolt, Dark Blast, Wisp, Rock + Torn Pages & Binding Service)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Which jar
Install **exactly one** jar. All variants share the same mod id and version, so two of them in `mods/` crash on start.

The build's version string was not raised for S08, so the file name alone does not tell you which build you have.
The S08 jars are the ones from the GitHub Actions run of this session (see "Where to get the jar" below).

| Your computer | Jar |
|---|---|
| Any Windows, Linux or Mac (Intel/AMD or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` |
| Windows, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` |
| Linux, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` |
| Mac (Intel or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-macos.jar` |
| Windows or Linux on an ARM processor | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` |

## Where to get the jar
This build was produced by GitHub Actions; the jars are attached to that workflow run as artifacts
(the sandbox that made the changes cannot download large files itself, so the jar is not in this folder).

1. Open the repository on GitHub → **Actions** → the newest **"Build, verify, and package"** run on the
   Mage Arena branch/PR of this session (the run that is fully green).
2. Scroll to **Artifacts** at the bottom of the run page.
3. Download `mage-arena-universal` (or the variant for your platform), unzip it, and take the jar.
4. `SHA256SUMS.txt` with the exact hashes of every variant is inside the `S04-delivery-all-variants`
   artifact of the same run (the packaging job verifies each jar before uploading).

Every uploaded jar was checked by CI for: `fabric.mod.json` version, the variant's
`assets/mage_arena/voice/variant.properties` platform list, required assets, and the absence of any
GameTest / JUnit / voice-sample files.

## Installation
1. Remove **every** other `mage_arena-*.jar` from your `mods` folder, including earlier `0.1.0-dev.2` builds.
2. Copy the new jar into `mods/`.
3. Start Minecraft. Keep your existing `config/mage_arena.json`; new S08 tunables are added with defaults
   and your edited values are kept.
4. Follow `S08-checklist.md`. OP commands (`/mage ...`) need cheats enabled in the test world.

## What is new in S08
- **Thunderbolt** (`/mage learn thunderbolt`): real lightning bolt, ~20 HP `magic_lightning` damage, vanilla
  Creeper/Villager/Pig conversions, solid-roof blocking, Freeze thawing, 2/3 staggered strikes at Level II/III.
- **Dark Blast** (`dark_blast`): instant piercing beam (~30 HP), pierces weak blocks, never breaks
  obsidian/bedrock, caster recoil.
- **Wisp** (`wisp`): slow seeking flames, zero damage, Glowing 30 s.
- **Rock** (`rock`): temporary 3×3×6 climbable stone pillar with ladders, 25 s lifetime, restores blocks.
- **Torn Pages + scroll slot**: 4 new items, load/eject into the Spell Book, one page = one Level I cast
  with 0 mana and no cooldown.
- **Binding Service API** (server side only; the Binding Table block/GUI and the Mana Dust / Arcane Core
  items are S11/S12 work).

## Reporting problems
Attach `logs/latest.log` and any file from `crash-reports/`, and say which checklist line failed.
For voice problems, a fresh recording (like `Untitled.mp3`) helps most.

## Not runtime-tested
CI compiled the mod, ran the JUnit suite, ran every GameTest batch (S00–S08), compiled in release mode
and packaged/verified all five variant jars. Nobody has run this build in a real client yet, so look at
these first:
- **Thunderbolt visuals/audio:** the bolt, cyan column FX and screen shake.
- **Dark Blast beam** direction and thickness, and the backward recoil feel.
- **Wisp** drift/seeking and the Glowing effect.
- **Rock** pillar shape, ladder climbing, 25 s restore, hit-to-shatter.
- **Torn Page** icons, tooltips and the scroll-slot lore line on the Spell Book.
- **Voice** for `"thunderbolt"` / `"thunder"`, `"dark blast"`, `"wisp"`, `"rock"`.

### Known gameplay nuance (not a bug)
A mob that spawned wearing **armour** takes slightly less than 20 damage from a Level I Thunderbolt
(e.g. 19.68 with 2 armour points), so a 20 HP zombie can survive with a sliver of health. The GameTest
asserts the damage dealt (~20 HP, never doubled) rather than guaranteed lethality.
