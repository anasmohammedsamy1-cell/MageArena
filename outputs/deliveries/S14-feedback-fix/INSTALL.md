# INSTALL.md — Mage Arena S14 Feedback Fix (Villager Appearance, Merchant UI, Crafting Stations)

This is a **fix release** for S14. It replaces the S14 jar — install it instead of
the S14 jar, never alongside it.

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
Use the jars attached to the current PR's GitHub Actions **Build, verify, and package** run. The full delivery artifact (`S14-delivery-all-variants`) contains all variants, `SHA256SUMS.txt`, this install file, and the feedback-fix checklist. The individual artifacts are named `mage-arena-universal`, `mage-arena-linux-x64`, `mage-arena-win-x64`, `mage-arena-macos`, and `mage-arena-arm-extra`.

Verify the downloaded jar against the SHA-256 in `SHA256SUMS.txt` before installing it.

## Installation
1. Remove every other `mage_arena-*.jar` from your Minecraft `mods` folder (including the S14 jar).
2. Copy the single jar for your platform into `mods`, alongside Fabric API `0.170.0+26.4.1`.
3. Start Minecraft 26.4.1 with Fabric and create a test world with cheats enabled.
4. Confirm the title screen loads and run `/mage reload`.
5. Follow `S14-FEEDBACK-FIX-checklist.md`, starting with the Arcane Wizard appearance check. OP commands require cheats.

## Reporting problems
Attach `logs/latest.log` and any file from `crash-reports/`, and include the checklist item that failed. If you use a custom config, also include `config/mage_arena.json`. For merchant-screen problems, say clearly whether the screen closed by itself and whether you were holding the right mouse button.

## Not runtime-tested
The current CI run compiles the common/client code, runs JUnit and the GameTest batches, and packages the variant jars. The following still need a real client and are **not** proven by automation — the checklist asks you to confirm them directly:
- Both merchant screens staying open after one right-click (and while holding right-click) in a real client, singleplayer and multiplayer.
- Arcane Wizard and Soup Sweetie outfits in every villager type/biome, with no magenta/black missing-texture patches.
- Arcane Altar and Soup Pot manual crafting plus recipe-book discovery in a real client.
- The new Soup Pot model from all sides and in the inventory.
- Persistence of professions, offers, and daily Mana Dust stock across a real restart.

S15 content is intentionally not part of this delivery.
