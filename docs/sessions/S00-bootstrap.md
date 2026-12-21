# S00 — Bootstrap and architecture
**Read:** spec 00, 01, 03 (only the build/resources parts), 13.

## Goal
A working empty mod skeleton, verified toolchain, and architecture ready for every later session.

## Tasks
- Research and record in `CONTEXT.md` the exact Fabric Loader / Fabric API / Loom / Java / mappings versions for MC 26.4 and how they were verified.
- Create the project with the package layout from spec 01 (core, voice, fx, items, mobs, world, npc, quest, config, datagen), mod id `mage_arena`, split client/server source sets if the toolchain supports it.
- Config system: JSON config (`config/mage_arena.json`) with typed classes, defaults for every tunable in the spec, hot-reload command `/mage reload` for OPs, and a **tunables registry** so a later `/mage balance_report` can print them.
- Translation infrastructure with `en_us` and `ar_eg`, helper for localized chat messages.
- Data attachments scaffolding for player data (mana, learned spells, levels, flag progress, rank, relic sockets).
- Tags: create `#mage_arena:nether_mobs` and `#mage_arena:bosses` with the lists from spec 06.
- CI: GitHub Actions workflow that builds the mod and runs tests.
- Create `THIRD_PARTY.md` skeleton, `docs/checklists/` folder, and fill the Toolchain section of `CONTEXT.md`.

## Acceptance
Game launches with the mod, `/mage reload` works, config generated, tags load, build + CI green.

## Out of scope
Any gameplay.
