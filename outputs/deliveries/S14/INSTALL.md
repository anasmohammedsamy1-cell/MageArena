# INSTALL.md — Mage Arena S14 (Villagers and NPCs)

## Requirements
- **Minecraft Java Edition:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Which jar
Install **exactly one** Mage Arena jar. All variants have the same mod id and version; installing more than one can crash the game.

| Your computer | Jar |
|---|---|
| Any Windows, Linux or Mac (Intel/AMD or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` |
| Windows, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` |
| Linux, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` |
| Mac (Intel or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-macos.jar` |
| Windows or Linux on an ARM processor | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` |

## Where to get the jar
Use the jars attached to the current PR's GitHub Actions **Build, verify, and package** run. The full delivery artifact contains all variants, `SHA256SUMS.txt`, this install file, the S14 checklist, and the repository bundle. The individual artifacts are named `mage-arena-universal`, `mage-arena-linux-x64`, `mage-arena-win-x64`, `mage-arena-macos`, and `mage-arena-arm-extra`; the combined artifact is `S14-delivery-all-variants`.

Verify the downloaded jar against the SHA-256 in `SHA256SUMS.txt` before installing it.

## Installation
1. Remove every other `mage_arena-*.jar` from your Minecraft `mods` folder.
2. Copy the single jar for your platform into `mods`, alongside Fabric API `0.170.0+26.4.1`.
3. Start Minecraft 26.4.1 with Fabric and create a test world with cheats enabled.
4. Confirm the title screen loads and run `/mage reload`.
5. Follow `S14-checklist.md`, starting with the Arcane Altar and Soup Pot profession checks. OP commands require cheats.

## Reporting problems
Attach `logs/latest.log` and any file from `crash-reports/`, and include the checklist item that failed. If you use a custom config, also include `config/mage_arena.json` so NPC prices, daily stock, cooldowns, and voice settings can be checked.

## Not runtime-tested
The current CI run compiles the common/client code, runs JUnit and the GameTest batches, and packages the variant jars. A real client survival playthrough is still required for:
- Gnome Peddler rendering and the actual merchant/trading screens.
- Real villager movement and profession acquisition in a survival world, including job-site restocking and the daily Mana Dust limit.
- Actual Archmagus chat/sound packet delivery to players in different dimensions.
- Microphone capture and recognition of the optional `mirror_mirror` phrase, plus the Mirror/gate visual experience.
- The complete S14 survival checklist, including pity over multiple trades and persistence across a real restart.

The resident Gnome data variant is persisted for the future S23 Gnome Village; S14 does not add that structure. Companions, hostile NPCs, and other S15–S26 content are intentionally not part of this delivery.
