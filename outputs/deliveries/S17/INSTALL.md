# Installing Mage Arena — S17 (Hollow Titan Oak + Ancient Treant)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` (or newer compatible `26.4.1` build)
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Installation
1. Download the matching platform jar from the green GitHub Actions run artifact **`S17-delivery-all-variants`** (for example `mage_arena-<modversion>+mc26.4.1-universal.jar` or your platform-specific variant).
2. Open your Minecraft instance's **`mods/`** folder.
3. **Remove all older Mage Arena jars** from `mods/` so only one jar is installed.
4. Copy the downloaded S17 jar into `mods/`.
5. Verify the SHA-256 checksum against `SHA256SUMS.txt` inside the CI artifact bundle.
6. Launch the game and follow **`S17-checklist.md`**.

## Reporting Problems
Attach:
- `logs/latest.log`
- Any file in `crash-reports/`
- Notes from `docs/FEEDBACK_TEMPLATE.md`

## Not runtime-tested in this authoring container
This authoring sandbox has no JDK 25, Gradle, `.git` remote, or Minecraft display/client, so **the jar was not built or launched here**. Please verify the GitHub Actions run of `.github/workflows/build.yml` is green across all 20 jobs before playtesting, and check these client-only features first in-game:
- **Ancient Treant 3D model, `128×128` texture, UV mapping, and animations** (walk sway, branch swing, Root Slam arm raise/smash, Phase 2 tremor & glowing heart core)
- **Boss health bar rendering** (green → red notched_10 transition and 48-block tracking range)
- **Flag Altar rising banner `ItemDisplay` animation** and lock timing while rising
- **Hollow Titan Oak lighting, canopy sky shafts, spiral walkway navigability, and bridge alignments**
- **Ambient forest sound volume/pitch and spore particle density** (including `reduceMotion: true`)
