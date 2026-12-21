# Mage Arena: install guide (S03b — 3D Spell Book, cast sequence & third person)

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
- **3D vanilla `BookModel` (enchanting table book):** purple/gold 64×32 texture (`assets/mage_arena/textures/entity/spell_book_3d.png`), gently cracked at idle, opening during cast, flipping pages rapidly during `PAGE_FLIP`, and closing smoothly during `RECOIL` (`SpellBookModelRenderer` + shared `BookVisualMath`).
- **Third-person floating Spell Book (F5 & other players):** `SpellBookAvatarState` duck interface, `AvatarRenderStateMixin`, `AvatarRendererMixin` (`extractRenderState`, `require = 0`), and `ThirdPersonBookLayer` registered via `LivingEntityRenderLayerRegistrationCallback`. Never accesses live `Player` entities during submission.
- **Full cast animation timing & state** (`CastSequence`, `BookCastState`, `SpellBookFx`): recognition flash (0–0.15 s), rapid page-flip sound & motes (0.15–0.50 s), charge glow + accelerated smooth hand spin with **zero hand dip/translation** (0.50–0.70 s), release burst (0.70–0.80 s), recoil settle (0.80–1.05 s), and cooldown dimming on both lighting and tint.
- **Release from the book:** Magic Missile spawns from the floating Spell Book's world position (using `BookMath.bookWorldOffset` and your tuned `fx.book.*` values), not from the eyes.
- **Burnt-edge fizzle:** low-mana fizzles puff smoke + ash, play a dull extinguish sound at the book position, apply a charred warm-dark tint, and apply no cooldown dim or camera kick.
- **Camera kick:** scaled by spell level (I/II/III), reversible so your true aim returns cleanly, and completely disabled when `accessibility.reduceMotion = true`.
- **Network sync:** `BookCastPayload` / `BookCastSync` broadcasts only ids and numbers to the caster and tracking players.
- **Minimal palette hook:** `SpellBookPalette` (16 spells from spec 04) for S03c.
- **S03 server GameTest:** `S03BookGameTests` verifying `PlayerBlockBreakEvents.BEFORE` cancels block breaking while holding the Spell Book.
- **Release guards:** `MageArenaClient`, `FirstPersonHandsMixin`, and `SpellBookRenderer` guard all dev tools behind `DevBuildFlags.DEV_TOOLS`.
- **All S03a Final tuned defaults preserved verbatim (`bookDefaultsVersion = 3`).**

## Not runtime-tested yet (be honest)
- **Build & tests:** This workspace container has no JDK 25, so Gradle compile, JUnit, GameTests, and the release compile check run in **GitHub Actions** (`.github/workflows/build.yml`).
- **Exact orientation/offsets in-game:** The 3D `BookModel` facing/tilt angles in first person and beside-player offsets in third person (F5) have not been viewed on screen yet; check them with `S03b-checklist.md` (and `visual-rig.yml` screenshots).
- **Mixin descriptor verification:** `AvatarRendererMixin` uses `extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V` with `require = 0`. Check `api-probe/signatures.txt` from the GitHub Actions run to confirm the exact 26.4.1 descriptor before shipping widely.
- **Visual rig screenshot assertions:** `.github/workflows/visual-rig.yml` runs Xvfb + Mesa lavapipe and uploads screenshots/logs; automated assertions still need to be added after the first successful render run.
- **Full FX framework, final Magic Missile look, `/mage fx`:** S03c.
- **Google Drive upload:** Not uploaded automatically from this container (no Drive upload tool). Download the delivery artifact from GitHub Actions (`S03b-delivery-universal`).
