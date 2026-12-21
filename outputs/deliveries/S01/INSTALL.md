# Mage Arena — install guide (session S01, engine and Magic Missile)

**Jar:** `mage_arena-0.1.0-dev+mc26.4.1.jar` (84347 bytes)
**SHA-256:** `e4704c27f3c05fca4531a25acd2b7b553cff7c090c2093c96a3cba9a17e82460`
(Check it with `sha256sum mage_arena-0.1.0-dev+mc26.4.1.jar` on Linux/macOS, or `certutil -hashfile mage_arena-0.1.0-dev+mc26.4.1.jar SHA256` on Windows.)

S01 adds the spell engine (learn, level, cast, mana, cooldowns), the mana HUD, and Magic Missile levels I to III.
Mana numbers and Magic Missile values marked as proposals are listed in the checklist (`S01.md`).

## Requirements

| Item | Required version |
|---|---|
| Minecraft Java Edition | **26.4.1** |
| Fabric Loader | **0.20.1** or newer (for Minecraft 26.4.1) |
| Fabric API | **0.170.0+26.4.1** (for Minecraft 26.4.1) |
| Java | **Java 25** |

Mage Arena declares Minecraft `~26.4` (any 26.4.x), but it was built and tested only on **26.4.1**.

## Steps

1. **Install Java 25** if you do not have it. Use the Java that your launcher uses for Minecraft 26.4.1.
2. **Install Fabric Loader 0.20.1** for Minecraft 26.4.1 with the Fabric installer from https://fabricmc.net/use/. Start the Fabric profile once, then close the game.
3. **Find your mods folder** (create it if it does not exist):
   - Windows: `%APPDATA%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
   - Other launchers: the `mods` folder of the Minecraft 26.4.1 instance.
4. **Remove old Mage Arena jars** from the `mods` folder (every `mage_arena-*.jar`, including the S00 one). Two Mage Arena jars at once will break the game.
5. **Put these two jars in the `mods` folder:**
   - `mage_arena-0.1.0-dev+mc26.4.1.jar` (this delivery)
   - Fabric API `fabric-api-0.170.0+26.4.1.jar` (https://modrinth.com/mod/fabric-api, version 0.170.0+26.4.1)
6. Start the game with the Fabric 26.4.1 profile. The first start creates `config/mage_arena.json`.

Do not put any other Mage Arena jar, `-sources` jar, or `-dev` jar in the `mods` folder.

## Test world
Create a new single-player world with **Allow Commands** (cheats) set to **ON**. The OP commands (`/mage learn`, `/mage level`, `/mage mana`) need it.
`/mage cast` is off by default. To test it, set `dev.chatCast` to `true` in `config/mage_arena.json`, then run `/mage reload`. Release builds must keep it `false`.

The full checklist is `S01.md` (in this folder). Work through it in order.

## Reporting a problem
Attach these files from your game folder:
- `logs/latest.log` (copy it right after the problem, before you restart the game)
- every file in `crash-reports/`, if the folder has any

Also give the step number from the checklist and what you expected. The template is `docs/FEEDBACK_TEMPLATE.md` in the project.

## Not runtime-tested (look here first)
The agent that built this jar could not open a game window in its sandbox. The in-game checks were **not** run by the developer.
The server rules were checked with GameTests in the development environment (11 S01 tests, all passing), and the JUnit tests passed (23 tests).

**Not runtime-tested:**
- **Mana HUD** (layout, colours, text position). Client-only code.
- **Magic Missile visuals** (particles, blast effect) and any fizzle visual or sound.
- **Arabic wording** (Egyptian Arabic, `ar_eg`). Written by the developer; a native check is needed.
- **Damage type data files** (JSON format not verified against Minecraft 26.4.1's registry rules). Check the Magic damage death messages if they show up.
- **Dedicated server** start with the jar. Not run: the EULA has not been accepted for a clean server smoke test.
- **Title screen and Mods list** with the delivered jar and Fabric API.
