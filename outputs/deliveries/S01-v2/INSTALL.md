# Mage Arena — install guide (session S01, fix pass v2: engine and Magic Missile)

**Jar:** `mage_arena-0.1.0-dev.2+mc26.4.1.jar` (90181 bytes). This is a **dev build**.
**SHA-256:** `dbb21977c3eea5849ccc38dc0d064931b3c08d5660f3487db18b69023e1dcdd3`
(Check it with `sha256sum mage_arena-0.1.0-dev.2+mc26.4.1.jar` on Linux/macOS, or `certutil -hashfile mage_arena-0.1.0-dev.2+mc26.4.1.jar SHA256` on Windows.)

This version replaces delivery v1 (`deliveries/S01/`). Remove the v1 jar before you install this one.

## What is new in v2
- **Magic Missile does not need aiming.** It finds the nearest valid mob within 24 blocks.
- **No blast.** Missiles never explode and never change blocks.
- **Level III is one bolt of 7 missiles.** With two or more targets in range it splits, one stream per target.
- **`/mage cast <spell>` works for any player in this dev build.** No OP and no config change needed.
  `/mage learn`, `/mage level` and `/mage mana` still need OP.
- The `dev.chatCast` config setting is gone. An old `"dev"` section in your config is ignored.

The full checklist is `S01.md` (in this folder). Its last section lists everything that was **not runtime-tested**.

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
4. **Remove old Mage Arena jars** from the `mods` folder (every `mage_arena-*.jar`, including the v1 and S00 ones). Two Mage Arena jars at once will break the game.
5. **Put these two jars in the `mods` folder:**
   - `mage_arena-0.1.0-dev.2+mc26.4.1.jar` (this delivery)
   - Fabric API `fabric-api-0.170.0+26.4.1.jar` (https://modrinth.com/mod/fabric-api, version 0.170.0+26.4.1)
6. Start the game with the Fabric 26.4.1 profile. The first start creates `config/mage_arena.json`.

Do not put any other Mage Arena jar, `-sources` jar, or `-dev` jar in the `mods` folder.

## Test world
Create a new single-player world with **Allow Commands** (cheats) set to **ON**. The OP commands (`/mage learn`, `/mage level`, `/mage mana`) need it.
`/mage cast` works for any player in this dev build, so you can test it with or without OP.

## Reporting a problem
Attach these files from your game folder:
- `logs/latest.log` (copy it right after the problem, before you restart the game)
- every file in `crash-reports/`, if the folder has any

Also give the step number from the checklist and what you expected. The template is `docs/FEEDBACK_TEMPLATE.md` in the project.

## Not runtime-tested (look here first)
The agent that built this jar could not open a game window in its sandbox. The in-game checks were **not** run by the developer.
The server rules were checked with GameTests in the development environment (`./gradlew runGameTest`: 26 of 26 required tests passed, 9 of them new for v2), and the JUnit tests passed (30 of 30).

**Not runtime-tested:**
- **Mana HUD** (layout, colours, text position). Client-only code.
- **Magic Missile visuals**: particles, the helix look, the split look, the hit chime, and any fizzle visual or sound.
- **Level III split point** (`splitDistance` 4 blocks) and the other Magic Missile tunables. These are proposals.
- **Arabic wording** (Egyptian Arabic, `ar_eg`). Written by the developer; a native check is needed.
- **Players and tamed pets as targets** with the pvp rule on. Only the server rule was tested, with GameTests.
- **Damage type data files** (JSON format not verified against Minecraft 26.4.1's registry rules). Check the Magic damage death messages if they show up.
- **Release build**: the release jar (no chat-cast command) was checked only at the build-flag level, not launched.
- **Voice casting**: not part of S01 (it is S02). S01 casts only with `/mage cast`.
- **Dedicated server** start with the jar. Not run: the EULA has not been accepted for a clean server smoke test.
- **Title screen and Mods list** with the delivered jar and Fabric API.
