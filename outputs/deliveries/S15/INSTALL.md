# Mage Arena — S15 Installation Instructions (Post-Playtest Rework)

- **Minecraft version:** `26.4.1`
- **Fabric Loader version:** `0.20.1` (or newer compatible with `26.4.1`)
- **Fabric API version:** `0.170.0+26.4.1`
- **Java requirement:** Java `25`
- **Mod jar:** Build via GitHub Actions (`build.yml`) and download the remapped variant jar matching your OS (or `universal`), e.g. `mage_arena-<version>+mc26.4.1-universal.jar` (do NOT install `-dev` or `-sources` jars).
- **Where to put it:** Place the jar inside your instance's `.minecraft/mods/` folder.
- **Upgrade note:** **Remove all older Mage Arena jars** from `mods/` before launching.
- **Preview sheet:** `docs/previews/s15-mob-comparison.png` (exact-scale orthographic silhouette sheet beside a `1.80m` player reference).
- **Reporting problems:** Attach `logs/latest.log` and any file from `crash-reports/`.

## Asset commit note
If exporting from a text-tracked workspace snapshot, make sure the regenerated binary PNGs from `python3 tools/art/generate_s15_mobs.py` (10× `128×128` entity textures, 10× `16×16` spawn eggs, and `docs/previews/s15-mob-comparison.png`) are committed before pushing to GitHub Actions.

## Not runtime-tested (verify first in-game)
Because this build environment did not have JDK 25, Gradle, `.git`, or a display/Minecraft client, **the following were NOT compiled or runtime-tested here** and must be verified after GitHub Actions `build.yml` passes:
- All 10 redesigned `128×128` mob models, textures, UV alignment, shadow radii, and animations (`S15MobModels`, `S15MobsClient`).
- Distinct silhouettes for Shadow Wizard vs Ember Wizard, enlarged Crystal Golem (`2.20×3.75m`) angled crystal clusters and shatter hiding, `2.85m` wingspan Storm Hawk flight pitch/banking/dive tuck.
- Frog Warrior animated mouth-attached telescoping tongue visual alignment.
- Boggart smooth 5-phase burrow sink/emerge animation, particles, and sounds.
- Bone Dog ballistic leap feel in uneven terrain.
- Storm Hawk real 3D flying pathing, altitude cruising, dive attack, and stronger wind-charge push feel.
- Spawn egg icons, ground/fluid placement, dispenser spawning, `GameEvent.ENTITY_PLACE`, and `Stats.ITEM_USED`.
- Real natural spawning density across Overworld, cave, swamp, and Nether biomes (and `config/mage_arena.json` `mobs.*` reload).
- All JUnit tests, GameTests, and all 5 variant JARs (must be confirmed green on GitHub Actions `build.yml`).
