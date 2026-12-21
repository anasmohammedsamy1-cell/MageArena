# S26 — Balance, QA, performance, release
**Read:** spec 13, 02, 08, 03, plus `CONTEXT.md` known issues.

## Tasks
- **Balance pass** using spec 13: playtest/simulate progression pacing, tune config defaults (damage, mana, costs, cooldowns, drop rates, structure frequency, soup prices), ensure nothing is trivially strong or tediously weak; record a balance table in `CONTEXT.md`.
- **Performance**: profile particles, structure generation, mob AI, temporary blocks; fix hot spots; verify server tick impact of a max-level co-op Fire Ball chain and a DOOM with many entities.
- **Robustness**: world reload, server restart mid-spell/mid-dungeon, multiplayer sync, edge cases (death, dimension change, disconnect during Worm Hole, mobGriefing off, pvp off).
- **Voice QA**: per-spell false-positive/false-negative tests with recorded clips, adjust boost/threshold defaults, calibration screen verified.
- **Packaging**: release build, README (install, voice setup, troubleshooting, config), CHANGELOG, `THIRD_PARTY.md` complete, version tag, final manual test checklist.
- Prepare the backlog for the later "shaders and other mods compatibility" phase (Iris/Sodium, screen distortion shaders for DOOM/Thunderbolt).

## Acceptance
Full playthrough from a fresh world to Magic Boomer, no crashes, stable FPS/TPS targets recorded in `CONTEXT.md`.
