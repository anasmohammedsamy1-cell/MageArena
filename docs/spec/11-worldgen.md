# 11 — World generation

## 11.1 Flags (5) and ordering
Flags are captured **in order**. The entrance gate of dungeon N opens only if the player has the advancement for flag N-1 (checked, not item-based). Flags are placed **~2000 blocks apart** 🔧, direction derived deterministically from the world seed, the first 1500–2500 blocks from spawn. A flag's site must satisfy its biome requirement within a search radius; if the vanilla biome is unavailable, see 11.4. One flag in the Nether (Flag 4, configurable to two).

| # | Name | Dimension / site | Footprint 🔧 | Theme / mechanic | Boss | Relic |
|---|---|---|---|---|---|---|
| 1 | **Hollow Titan Oak** | Overworld forest | 130x130, 90 tall + 40 underground | giant hollow tree, ascend from roots to canopy, hanging platforms, spider/ant nests spawn extra mobs | Ancient Treant 200 HP | Heartwood Acorn |
| 2 | **Sunken Toad Temple** | Overworld swamp/mangrove | 140x140x70, half flooded | ziggurat with **water-level puzzles** (valves change flood levels), flooded chambers need Water Breathing or Pixie Dust | Toad King 280 HP | Toad King's Tongue-Stone |
| 3 | **Crystal Cathedral** | Overworld underground (large cave) | 170x170x90 | **light-refraction puzzles** move crystals to aim beams at seals, crystals reflect Magic Missile/Dark Blast | Prism Guardian 400 HP (weakness changes with beam colour) | Prism Core |
| 4 | **Lava Castle** | **Nether** (~700–900 blocks from Nether origin 🔧) | 180x180x100 on a lava lake | 5 towers linked by narrow bridges; **Fire Ball is useless** here (Nether mobs and Ember Wizards resist), forces Freeze/Magic Missile/Dark Blast | Ember Warlock 350 HP | Ember Heart |
| 5 | **Mausoleum & Catacombs** | Overworld, Dead Forest | 200x200 surface + 160x160x50 below | mausoleum with breakable vases, catacombs maze, bone traps, skeleton hordes, Broken Hilt + Blade here | Lich 600 HP | Lich's Phylactery |

Flag resources (for soups): Flag 1 Log, Flag 2 Toad, Flag 3 Crystal, Flag 4 Fire Crystal 🔧, Flag 5 Bone Dust 🔧 (flavour drops in the chamber). Mushroom and Stone come from Spore Warren and Storm Citadel.

## 11.2 Dungeon flow (all 5 flag dungeons, Ancient-City-style exploration, each with its own identity)
1. One entrance (Talking Mirror at the gate), a different exit after completion.
2. 4–6 sealed **chambers**. A chamber's seal opens only after its scripted mob waves (Seal Spawner) are dead. Seal counter shown on the action bar ("Seals 2/5").
3. Optional hidden rooms: Torn Pages, resources, fruit.
4. Final chamber: boss. When it dies, the **Flag rises** from the altar (animation, Goblin Archmagus announcement) and **then** the chest unlocks.
5. **Chest** (per-player loot, like vaults): guaranteed Flag Compass for the next flag, Mana Dust, Magic Ore, 1–2 Torn Pages, the Relic, spell orb if listed in 02, plus a random dangerous-grade roll (enchanted diamond pieces, Netherite Scrap, Spell Essence Fruit). Flag 3's chest also includes the Nether Flag Compass. Flag 3 also unlocks the second relic socket.
6. Reset rule 🔧: if all players leave and 20 min pass without completion, chambers reset. After completion the dungeon is "cleared": boss does not respawn, chest is once per player. Flag progress is per-player (advancement).
7. Build with modular room pieces + code-built set pieces (tree, ziggurat, cathedral crystals, castle), distinct palette, lighting, ambient sounds and music cues.
8. Natural spawn overrides apply to open areas around/between chambers; chambers use scripted waves so sealing is deterministic.

## 11.3 Loot/combat structures (no flag, for materials, optional)

| Structure | Footprint 🔧 | Identity | Contents |
|---|---|---|---|
| **Spore Warren** | 150x150x60 underground | giant mushroom caverns, spore gas clouds in high areas, bounce pads | Sporelings, Mushroom Men, mini-boss Myconid Queen 250 HP; Pixie Dust orb, Sporecap Pendant, mushrooms |
| **Storm Citadel** | 160x160, 150 tall (Misty Mountains) | sky fortress, wind that pushes, random lightning, moving platforms, **Sky Altar** (Ghast quest), Mountain Egg hidden under the mountain | Storm Hawks, Shadow Wizards, mini-boss Storm Sovereign 450 HP; Storm Feather, Thunderbolt/Rock/Blink pages |
| **Obsidian Fortress** | 120x120x60 | black stealth fortress, one entrance, different exit, patrols, traps | guards, vault with Polymorph orb, rare loot |
| **Gnome Village** | 120x120 | small wooden village in forest, rope bridges | Gnome Peddlers, trade hub |
| **Training Grounds** | 60x60 | dummies, mic calibration | calibration NPC (Talking Mirror) |
| **Soup Shack** | 20x20 | cosy hut | spawns Soup Sweetie, Soup Pot |
| **Arcane Library** | 50x50 | lore books about the arena, Goblin Archmagus, factions | lore books (written books), Divine Light/Bubble pages, Spell Orbs (rare) |

Mountain Egg: hidden under the mountain, does nothing (Easter egg advancement only).

## 11.4 Biome strategy
Prefer vanilla biome tags for site selection (forest, swamp/mangrove, deep cave, mountain, dark forest). For the **Dead Forest** the agent must evaluate and report in CONTEXT.md before building: (a) a data-driven custom biome injected without hard dependencies, (b) an optional lightweight dependency, (c) a structure-scale terraform + decoration over a dark forest. Pick (a) or (c) unless blocked. No new dependency without approval.

## 11.5 Structure authoring approach
Large organic shapes (giant tree, ziggurat, crystal cavern, castle) via code-built set pieces with a seeded RNG; rooms via modular template pools/pieces. A builder toolkit (sphere, cylinder, arch, spiral, noise, symmetry, palette blocks) is created in S05 and reused.
