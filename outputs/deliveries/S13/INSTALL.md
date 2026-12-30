# INSTALL.md — Mage Arena S13 (Flag Compasses, Loot & Unlocks)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Which jar
Install **exactly one** jar. All variants have the same mod id and version; installing more than one Mage Arena jar can crash the game.

| Your computer | Jar |
|---|---|
| Any Windows, Linux or Mac (Intel/AMD or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` |
| Windows, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` |
| Linux, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` |
| Mac (Intel or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-macos.jar` |
| Windows or Linux on an ARM processor | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` |

## Where to get the jar
Use the jars attached to the current PR's GitHub Actions **Build, verify, and package** run. The full delivery artifact contains all variants, `SHA256SUMS.txt`, this install file, the S13 checklist, and the repository bundle. The individual artifacts are named `mage-arena-universal`, `mage-arena-linux-x64`, `mage-arena-win-x64`, `mage-arena-macos`, and `mage-arena-arm-extra`.

## Installation
1. Remove every other `mage_arena-*.jar` from your Minecraft `mods` folder.
2. Copy the single jar for your platform into `mods`.
3. Start Minecraft 26.4.1 with Fabric and create a test world with cheats enabled.
4. Confirm the title screen loads and run `/mage reload`.
5. Follow `S13-checklist.md`, starting with the compass give commands. Use `/mage give flag_compass` and `/mage give nether_flag_compass` for the first checks.

## Reporting problems
Attach `logs/latest.log` and any file from `crash-reports/`, and include the checklist item that failed. If you use a custom config, also include `config/mage_arena.json` so the compass rates and trade cost can be checked.

## Not runtime-tested
The current CI run compiles the common/client code, runs JUnit and the GameTest batches, and packages the variant jars. A real client survival playthrough is still required for:
- Flag Compass needle animation and the cross-dimension spinning hints.
- Per-player flag progress, dungeon-chest claiming, and the once-per-player claim gate in a live world.
- Actual vanilla chest opening and the observed compass drop rates.
- The hidden Apprentice and First Boom advancement rewards in a live world.

The replacement-compass offer is **data only** in S13. There is no Gnome Peddler entity or trade-list integration yet; that remains S14 work. The S25 visible quest tab is also intentionally not part of this build.
