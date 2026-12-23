# INSTALL.md: Mage Arena S04 (Fire Ball, voice tuned to your recording)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` or newer
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Which jar
Install exactly one. The version number in the file name was not raised, so do not go by it: this build has the same name as earlier builds, and it is newer than the `0.1.0-dev.6` jar on Google Drive (S03b).

| Your computer | Jar |
|---|---|
| Any Windows, Linux or Mac (Intel/AMD or Apple Silicon) | `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` |
| Windows, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-win-x64.jar` |
| Linux, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-linux-x64.jar` |
| Mac, smaller file | `mage_arena-0.1.0-dev.2+mc26.4.1-macos.jar` |
| Windows or Linux on an ARM processor | `mage_arena-0.1.0-dev.2+mc26.4.1-arm-extra.jar` |

## Installation
1. Remove every other `mage_arena-*.jar` from your `mods` folder, including `0.1.0-dev.6`.
2. Copy the new jar into the `mods` folder.
3. Start Minecraft. Keep your `config/mage_arena.json`: the old Fire Ball voice numbers in it are replaced automatically, and your other voice settings stay.
4. To confirm the new voice settings are active, open `config/mage_arena.json` after the first start. Under `voice`, `spells`, `fire_ball` it must say `boost` 1.0 and `threshold` 0.15. If it shows other numbers, you had changed them yourself and they were kept: set these two by hand.
5. Follow `S04-checklist.md`, starting with item 6 (voice). Use a test world with cheats on for the `/mage` commands.

## Reporting problems
Attach `logs/latest.log` and any file from `crash-reports/`, and say which checklist item failed. For voice problems, a new recording like `Untitled.mp3` helps most.

## Not runtime-tested
Your recording was played through the mod's recognizer in GitHub Actions. The following was not tested in a running game:
- **Voice with a live microphone:** Fire Ball at your normal mic position, and all other spells.
- **Fire Ball visuals and sounds:** the orb, its trail, the moving light and the explosion camera shake.
- **Spell Book:** how it follows the camera in first person, and its place in third person.
- **Screens and HUD:** `/mage voice`, `/mage book tune`, the mana bar and the mic icon.
