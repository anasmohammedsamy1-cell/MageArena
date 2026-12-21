# S05 — World foundation, dungeon engine, test dungeon (vertical slice)
**Read:** spec 11, 06, 10 (boss table), 09 (Archmagus, Mirror), 02 (2.5), 08 (compasses).

## Goal
Prove the riskiest system early: deterministic flag placement, gating, a full dungeon flow with seals/boss/flag/per-player chest, and the structure toolkit.

## Tasks
- Deterministic flag chain: from seed, 5 flag sites ~2000 blocks apart, first 1500–2500 from spawn, biome suitability search, Flag 4 in the Nether (config allows 2 Nether flags). Persist chosen sites in world data. `/mage locate` (OP) for debugging.
- Gate logic: dungeon N entrance opens only if the player has flag N-1 advancement.
- Target resolution service for compasses (next flag by per-player progress, dimension rules); compass items themselves come in S13.
- Biome strategy report: investigate and decide how to obtain the Dead Forest (options a/b/c in spec 11.4), record the decision in `CONTEXT.md`, prototype it (final build in S21).
- **Structure authoring toolkit**: procedural builder library (sphere, cylinder, arch, spiral, noise, symmetry, palette-based blocks) + modular room-piece system (jigsaw/template pools or custom StructurePieces) with seeded RNG, terrain adaptation, and a debug command `/mage place <structure|piece>`.
- Flag block (altar) with rising animation + Goblin Archmagus announcement hook (simple chat+sound for now), chest unlock hook, **per-player loot** (vault-like).
- **Dungeon engine**: chambers, Seal Spawner waves, seal counter on the action bar, reset rule (20 min), cleared state, boss-death -> flag -> chest sequence, Talking Mirror gate prop (static for now).
- **Test dungeon** (placeholder rooms, 3 chambers) using placeholder vanilla mobs and a placeholder vanilla boss (Placeholder: replaced in S17+). Flag chest contains a Fire Ball-themed test reward and a note item.

## Acceptance
Enter test dungeon, clear chambers in order, boss dies, flag rises, chest opens once per player, gating works with advancement flags, `/mage locate` shows consistent sites across restarts, generation time acceptable.

## Out of scope
Real dungeon designs, real mobs.

## CHECKPOINT 1 (human)
Play: say "fire ball" -> book animation -> Fire Ball at all levels (via debug level) -> test dungeon -> flag -> chest. Fill the feedback template before S06.
