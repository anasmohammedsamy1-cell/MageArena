# Mage Arena — install guide (session S00, bootstrap)

**Jar:** `mage_arena-0.1.0-dev+mc26.4.1.jar`
**SHA-256:** `8490bdbd260a4c6b781c74bae193141fc0b185750743ddac0e9d2390d0d67292`
(Check it with `sha256sum mage_arena-0.1.0-dev+mc26.4.1.jar` on Linux/macOS, or `certutil -hashfile mage_arena-0.1.0-dev+mc26.4.1.jar SHA256` on Windows.)

S00 is the bootstrap: the mod loads, creates its config, and has `/mage reload`. It has no gameplay yet.

## Requirements

| Item | Required version |
|---|---|
| Minecraft Java Edition | **26.4.1** |
| Fabric Loader | **0.20.1** or newer (for Minecraft 26.4.1) |
| Fabric API | **0.170.0+26.4.1** (for Minecraft 26.4.1) |
| Java | **Java 25** (Minecraft 26.x requires it; the Fabric launcher profile uses it) |

Mage Arena declares Minecraft `~26.4` (any 26.4.x), but it was built and tested only on **26.4.1**.

## Steps

1. **Install Java 25** if you do not have it. Use the Java that your launcher uses for Minecraft 26.4.1.
2. **Install Fabric Loader 0.20.1** for Minecraft 26.4.1 with the Fabric installer from https://fabricmc.net/use/ (choose Minecraft 26.4.1 and loader 0.20.1). Start the new Fabric profile once, then close the game.
3. **Find your mods folder** (create it if it does not exist):
   - Windows: `%APPDATA%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
   - Other launchers (for example Prism, MultiMC, CurseForge): the `mods` folder of the Minecraft 26.4.1 instance.
4. **Remove old Mage Arena jars** from the `mods` folder. Delete every earlier `mage_arena-*.jar` (any version, any name that starts with `mage_arena`). Two Mage Arena jars at the same time will break the game.
5. **Put these two jars in the `mods` folder:**
   - `mage_arena-0.1.0-dev+mc26.4.1.jar` (this delivery)
   - Fabric API `fabric-api-0.170.0+26.4.1.jar` (download from https://modrinth.com/mod/fabric-api or https://www.curseforge.com/minecraft/mc-mods/fabric-api, version 0.170.0+26.4.1 for Minecraft 26.4.1)
6. Start the game with the Fabric 26.4.1 profile. The first start creates `config/mage_arena.json` in your game folder.

Only these two jars are needed. Do not put any other Mage Arena jar, `-sources` jar, or `-dev` jar in the `mods` folder.

## Test world
Create a new single-player world with **Allow Commands** (cheats) set to **ON**. OP commands such as `/mage reload` need it. The full checklist is in `S00.md` (in this folder).

## Reporting a problem
Attach these files from your game folder:
- `logs/latest.log` (copy it right after the problem, before you restart the game)
- every file in `crash-reports/`, if the folder has any

Also say what you did, what happened, and what you expected. The template is `docs/FEEDBACK_TEMPLATE.md` in the project.

## Not runtime-tested (where to look first)
The agent that built this jar could not open a game window in its sandbox, so the in-game checks were **not** run.

What was observed: a client dev run of the project (not this delivered jar) loaded the mod on the client side ("Mage Arena initialized (44 tunables registered)", "Mage Arena client initialized"). No title screen was reached.

**Not runtime-tested** (look here first if something looks wrong):
- **Title screen, world creation, and the Mods list** with the delivered jar and Fabric API.
- **In-game `/mage reload`** (success message, the warning for out-of-range values, the failure message for broken JSON) and the **Egyptian Arabic** failure message.
- **Permission refusal** for non-OP players.
- **Dedicated server** start with the jar (only the build's automated tests ran).
- **Client-only features:** none exist in S00. Renderers, HUD, screens, sounds, and voice capture are for later sessions. The client entrypoint only logs.

## Contents of the jar
`fabric.mod.json` (version `0.1.0-dev+26.4.1`), `com/magearena/**` classes (Java 25), `assets/mage_arena/lang/en_us.json` and `ar_eg.json`, `data/mage_arena/tags/entity_type/nether_mobs.json` and `bosses.json`, and `LICENSE_mage_arena` (MIT). The jar has no mixin config (the mod has no mixins), and no test or gametest classes.
