# Mage Arena — S15 Installation Instructions

- **Minecraft version:** `26.4.1`
- **Fabric Loader version:** `0.20.1` (or newer compatible with `26.4.1`)
- **Fabric API version:** `0.170.0+26.4.1`
- **Java requirement:** Java `25`
- **Mod jar:** Build via GitHub Actions (`build.yml`) and download the remapped variant jar matching your OS (or `universal`), e.g. `mage_arena-<version>+mc26.4.1-universal.jar` (do NOT install `-dev` or `-sources` jars).
- **Where to put it:** Place the jar inside your instance's `.minecraft/mods/` folder.
- **Upgrade note:** **Remove all older Mage Arena jars** from `mods/` before launching.
- **Reporting problems:** Attach `logs/latest.log` and any file from `crash-reports/`.

## Not runtime-tested (verify first in-game)
Because this build environment did not have JDK 25, Gradle, or a display/Minecraft client, **the following were NOT compiled or runtime-tested here** and must be verified after GitHub Actions `build.yml` passes:
- Custom blocky 3D mob models, textures, and animations for all 10 S15 mobs (`S15MobModels`, `S15MobsClient`).
- Spawn egg icons and right-click placement (`MageSpawnEggItem`).
- Mob sounds, visual casting poses, Boggart burrow sink animation, Crystal Golem shoulder shard hiding, Storm Hawk wing flap/dive pitch.
- Real natural spawning balance across Overworld, cave, swamp, and Nether biomes (and `config/mage_arena.json` `mobs.*` weights).
- All JUnit tests and GameTests (must be confirmed green on GitHub Actions `build.yml`).
