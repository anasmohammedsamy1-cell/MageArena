# Mage Arena: install guide (S03b — cast sequence, book-origin release, API probe)

**Install exactly ONE Mage Arena jar.** Copy `mage_arena-0.1.0-dev.2+mc26.4.1-universal.jar` (from the GitHub Actions `S03b-delivery-universal` artifact) into your `mods/` folder, and remove any older `mage_arena-*.jar`.

This is a **dev build** (`/mage book`, `/mage book tune`, `/mage cast` are on). Release builds (`-Pmagearena.release=true`) set `DevBuildFlags.DEV_TOOLS = false` and `CHAT_CAST = false`, disabling all dev tools and overlays.

## Verify the download
```sh
sha256sum -c SHA256SUMS.txt
```

## Requirements
| Item | Required version |
|---|---|
| Minecraft Java Edition | **26.4.1** |
| Fabric Loader | **0.20.1+** |
| Fabric API | **0.170.0+26.4.1** |
| Java | **Java 25** |
| Microphone | Required for voice casting in release builds |

## What is in S03b
- **Full cast animation timing & state** (`CastSequence`, `BookCastState`, `SpellBookFx`): recognition flash (0–0.15 s), rapid page-flip sound & motes (0.15–0.50 s), charge glow + accelerated smooth hand spin with **zero hand dip/translation** (0.50–0.70 s), release burst (0.70–0.80 s), recoil settle (0.80–1.05 s), and cooldown dimming on the book lighting.
- **Release from the book:** Magic Missile spawns from the floating Spell Book's world position (using `BookMath.bookWorldOffset` and your tuned `fx.book.*` values), not from the eyes.
- **Burnt-edge fizzle:** low-mana fizzles puff smoke + ash and play a dull extinguish sound at the book position, darken the book briefly, and apply no cooldown dim or camera kick.
- **Camera kick:** scaled by spell level (I/II/III), reversible so your true aim returns cleanly, and completely disabled when `accessibility.reduceMotion = true`.
- **Network sync:** `BookCastPayload` / `BookCastSync` broadcasts only ids and numbers to the caster and tracking players.
- **3D purple book texture:** `assets/mage_arena/textures/entity/spell_book_3d.png` (64×32 matching vanilla `BookModel` UVs).
- **Minimal palette hook:** `SpellBookPalette` (16 spells from spec 04) for S03c.
- **S03 server GameTest:** `S03BookGameTests` verifying `PlayerBlockBreakEvents.BEFORE` cancels block breaking while holding the Spell Book.
- **Release guards:** `MageArenaClient`, `FirstPersonHandsMixin`, and `SpellBookRenderer` now guard all dev tools behind `DevBuildFlags.DEV_TOOLS`.
- **All S03a Final tuned defaults preserved verbatim (`bookDefaultsVersion = 3`).**

## Not runtime-tested / pending API probe (be honest)
- **Build & tests:** This workspace container has no JDK 25, so Gradle packaging, JUnit, GameTests, and the release compile check run in **GitHub Actions** (`.github/workflows/build.yml`).
- **3D vanilla `BookModel` open/close/flip & third-person floating book layer:** Evaluated as **feasible** on 26.4.1, but **not yet wired into Java** until the GitHub Actions `javap` API probe uploads `api-probe/signatures.txt` with exact MC 26.4.1 descriptors for `BookModel`, `ModelLayers`, `AvatarRenderer`, `AvatarRenderState`, `RenderLayer`, and `RenderTypes` (per AGENTS.md rule 2).
- **Visual rig screenshot assertions:** `.github/workflows/visual-rig.yml` runs Xvfb + Mesa lavapipe and uploads screenshots/logs; automated assertions wait for the third-person and `BookModel` renderers.
- **Full FX framework, final Magic Missile look, `/mage fx`:** S03c.
- **Google Drive upload:** Not uploaded automatically from this container (no Drive upload tool). Download the delivery artifact from GitHub Actions (`S03b-delivery-universal`).
