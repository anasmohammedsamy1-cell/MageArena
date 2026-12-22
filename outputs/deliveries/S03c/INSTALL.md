# INSTALL.md — Mage Arena S03c (`universal` dev build)

## Requirements
- **Minecraft:** `26.4.1` (declared range `~26.4`)
- **Fabric Loader:** `>=0.20.1`
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`
- **Artifact:** `mage_arena-0.1.0-dev+mc26.4.1-universal.jar` (from GitHub Actions artifact `S03c-delivery-universal`)
- **Verify integrity:** check against `SHA256SUMS.txt` in the same artifact folder.

## Installation
1. Remove any older `mage_arena-*.jar` files from your `mods/` folder (all variants share the same mod id and conflict).
2. Copy `mage_arena-0.1.0-dev+mc26.4.1-universal.jar` into your Minecraft `mods/` folder.
3. Launch Minecraft `26.4.1` with Fabric Loader `0.20.1+` and Fabric API `0.170.0+26.4.1`.
4. Open a test world with **cheats enabled** for `/mage learn`, `/mage level`, `/mage mana`, `/mage reload`, and dev commands (`/mage book`, `/mage cast`, `/mage fx`).

## Reporting Problems
Attach:
- `logs/latest.log`
- Any file under `crash-reports/`
- The exact jar filename & GitHub Actions run number
- Your test notes from `S03c-checklist.md`

## Not runtime-tested (built & verified statically; awaiting GitHub Actions + your in-game check)
- **Local container has no JDK 25 and no display**, so compilation, JUnit unit tests, GameTests, release-mode compile (`-Pmagearena.release=true`), and packaging run in **GitHub Actions** when pushed.
- **Not runtime-tested in a live Minecraft client:**
  - New `spell_book_3d.png` and all 16 `spell_book_page_<spell_id>.png` (`64×32`) vanilla `BookModel` UV alignment on both 1P and 3P floating books.
  - Hold-to-open book animation on equip/unequip in both 1P and 3P, plus smooth mid-flip page swap & resting landing on the target spell page.
  - Third-person `AvatarRendererMixin` clearing only the Spell-Book-holding hand item state and restoring `HumanoidModel.ArmPose.EMPTY` while keeping the book floating independently.
  - New `spell_book.png` (`16×16`), `mana_bar_{bg,fill}.png`, and `mic_*.png` HUD rendering via `GuiPipeline.TEXTURED`.
  - Particle density, brightness, readability, ambient motes, and FPS across all 16 `SpellBookVfxSpec` patterns and `ClientFxEngine` emitters at levels I / II / III.
  - `ScreenShakeService` feel at levels II / III and zero-shake check under `reduceMotion: true`.
  - Layered vanilla sound balance (`Magic Missile` whistle-like cast, travel, split, impact, and fizzle).
  - `/mage fx <spell> <level> [slow] [loop]` playback and particle-budget overlay layout.
  - Custom `assets/mage_arena/particles/*.json` sprites are shipped for resource-pack override readiness; runtime emission currently drives `DustParticleOptions` + vanilla `ParticleTypes` pending MC 26.4.1 custom particle factory verification.
