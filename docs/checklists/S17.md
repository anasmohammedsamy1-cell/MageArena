# S17 Manual Test Checklist — Hollow Titan Oak + Ancient Treant

> **Status:** Implemented, pending CI green run & human playtest (do NOT mark S17 accepted until tested in-game).

## 1. Install
1. Install the jar from `outputs/deliveries/S17/INSTALL.md` (no Gradle). Remove any older Mage Arena jars from `mods/`.
2. Launch Minecraft `26.4.1` with Fabric Loader `0.20.1`, Fabric API `0.170.0+26.4.1`, and Java `25`.
3. Create a fresh **Survival** world (with **cheats enabled** for OP test commands).

## 2. Worldgen & Structure Visuals
1. Run `/mage tp_flag 1` (or locate via `/mage locate` and walk to Flag 1).
2. Confirm the **Hollow Titan Oak** generates cleanly with:
   - Giant `~130×130` footprint, deep curved buttress roots underground (`-40`, clamped above bedrock), broad layered canopy dome (`+90`).
   - Open south entrance courtyard, oak arch, and **Talking Mirror** on its pedestal.
   - No chunk-loading freezes, missing blocks, or buried entrance.
3. Inspect `docs/previews/s17-hollow-titan-oak-preview.png` alongside the in-game structure and boss.
4. Optional dev rebuild test: run `/mage place hollow_titan_oak` in an open area and confirm multi-tick chunk-safe placement completes cleanly and populates the 3 hidden loot barrels.

## 3. Navigation, Nests & Hidden Rooms
1. Enter the south courtyard without holding any previous flags — **Flag 1 must be open immediately**.
2. Confirm **Flags 2–5** remain gated (`/mage tp_flag 2` shows locked message until Flag 1 is cleared).
3. Ascend the spiral wooden walkway from Root Vault (`y-18`) through all **5 chambers** (`Seals 0/5 → 5/5`) up to the canopy boss arena (`y+66`), checking hanging wooden platforms and bridges are Survival-navigable without getting stuck or clipping.
4. Approach the **3 spider/cave-spider nest rooms**: verify cobwebs, warning chat cue, bounded spawns (never exceeding `world.hollowTitanOak.nestMaxActiveMobs`), and cleanup after reset/completion.
5. Locate the **3 hidden mossy rooms** and open their barrels: confirm Torn Pages, Mana Dust, Magic Ore, Oak Logs, Heartwood Acorn / Wildroot loot.
6. Listen for soft ambient timber creaking & gentle spore particles inside the tree; toggle `reduceMotion: true` in `config/mage_arena.json` + `/mage reload` to confirm ambient particles pause.

## 4. Combat Waves & Ancient Treant Boss
1. Fight through all **5 chambers** (2 waves each): confirm scripted S15 mobs spawn (`Thorn Treant`, `Shadow Wizard`, `Skeleton Army`, vanilla `Skeleton`) and `Seals X/5` updates on the action bar.
2. Confirm the **Ancient Treant** (`~4.6m` tall, glowing amber eyes & heart core, mossy oak bark texture, green notched boss bar) spawns **only after all 5 seals clear**.
3. Verify boss mechanics & spec 06 rules:
   - Boss health bar appears within 48 blocks (green in Phase 1, red in Phase 2).
   - **Root Slam** raises both arms in a clear windup telegraph before smashing down (dodgeable, Slowness + knockup + radial falloff).
   - **Phase 2 (≤50% HP):** enraged banner/chat alert, faster movement & cooldowns, bounded `Skeleton Army` guard summons (cleaned up on death).
   - Immune to **Freeze**, **Polymorph**, **Worm Hole** entry, and **Sticky Tongue** pulls; takes **50% damage from Fire Ball**.
   - Model animation sanity: legs stride, branch swing attacks, arms lift high during Root Slam windup, heart pulses in Phase 2, no texture clipping/inverted faces/black UV boxes.

## 5. Completion Sequence, Chest & Reset Persistence
1. Defeat the Ancient Treant.
2. **Watch the completion order carefully:**
   - First, the Flag 1 banner rises from the **Flag Altar** and action bar says the flag is rising.
   - **While the flag is still rising**, right-click the Dungeon Chest — confirm it stays **locked** and the exit bars remain closed.
   - Once the flag rise finishes, confirm the exit gate opens, the Dungeon Chest unlocks, the **Goblin Archmagus** announces capture, and the exit message plays.
3. Open the unlocked Dungeon Chest and verify Flag 1 rewards:
   - Personalized **Flag Compass** pointing to Flag 2
   - **Mana Dust** (table + bonus), **Magic Ore**, **Heartwood Acorn**, **Freeze Spell Orb**, 1–2 **Torn Pages**, 35% dangerous-grade bonus roll, Dungeon Note, **+8 Oak Logs** bonus
   - Right-clicking again shows already-claimed (per-player claim-once).
4. Leave and reload the world: confirm the cleared Hollow Titan Oak never resets, regenerates, or respawns its boss.
5. In a separate fresh world, start Chamber 1, leave empty for 20+ min (or lower `world.dungeonResetMinutes` + `/mage reload`): confirm incomplete progress resets to `Seals 0/5`, nest mobs clear, and **Flag 1 entrance stays open**.
6. Verify regular S15 mobs still spawn naturally outside the dungeon as before.

## 6. Report Issues
Attach `logs/latest.log`, any file under `crash-reports/`, and your findings via `docs/FEEDBACK_TEMPLATE.md`.
