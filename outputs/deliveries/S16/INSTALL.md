# Mage Arena — S16 Companions (`INSTALL.md`)

## Requirements
- **Minecraft:** `26.4.1`
- **Fabric Loader:** `0.20.1` (or newer compatible)
- **Fabric API:** `0.170.0+26.4.1`
- **Java:** `25`

## Installation
1. Download the matching `mage_arena-<version>+mc26.4.1-<variant>.jar` from the **`S16-delivery-all-variants`** GitHub Actions artifact (use `universal` if unsure).
2. Remove **all** older Mage Arena jars from your Minecraft `mods/` folder.
3. Place the new S16 jar into your `mods/` folder.
4. Launch Minecraft and follow `S16-checklist.md` (with **Cheats ON** in your test world for `/mage` OP commands).

## Companion Preview Sheet
- `s16-companion-comparison.png` (also in `docs/previews/s16-companion-comparison.png`) shows the exact-scale Golem and Mushroom Man silhouettes beside a `1.80m` player reference.

## Reporting Problems
Please attach:
- `logs/latest.log`
- Any file created in `crash-reports/`
- Which checklist step failed and what you saw on screen.

## Not runtime-tested
The following were **not** runtime-tested in a live Minecraft client during implementation:
- Client entity renderers, 3D model proportions, UV alignment, Golem arm swing & Adept/Master crystal layer visibility, Mushroom Man squash/stretch bounce animation.
- `16×16` charm icons in hotbar, inventory, and crafting grid.
- Sound cues (`amethyst_block.chime`, `block.stone.hit`, `slime.jump`, `player.levelup`).
- Particle FX (`enchant`, `spore_blossom_air`, `happy_villager`, `totem_of_undying`) and `reduceMotion` suppression.
- Voice recognition / client microphone features (unchanged in S16).
