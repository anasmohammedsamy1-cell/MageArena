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

## Not runtime-tested (verify first in-game)
The GitHub Actions build (JDK 25) compiles the mod, runs the JUnit and server GameTests and checks the five variant jars. **No real Minecraft client was run**, so check these by hand:
- The 10 mob models, textures, UV alignment, shadow sizes and animations, including Storm Hawk pitch/banking and the Frog Warrior tongue.
- Boggart burrow animation, particles and the stone-hit sounds (Boggart and Crystal Golem).
- How the Bone Dog leap and Storm Hawk flight, dive and wind push feel on real terrain.
- Spawn egg icons and water-surface placement.
- Natural spawn density in Overworld, cave, swamp and Nether biomes.
