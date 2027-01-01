# 10 — Mobs

All mod mobs use **natural spawning** (biome spawn tables and structure `spawn_overrides`, like cows/sheep/blazes in a fortress), not one-time placement at world creation. Vanilla-style blocky models (`128×128` pixel-art atlases with zero UV overlaps), unique animations and AI per mob; each mob has its own combat behaviour. HP, armor, cooldowns, and spawn weights 🔧 live in `config/mage_arena.json` under `mobs.*`.

> **Spawning scope note (deferred to S17–S22):** During S15 (before custom dungeon structures exist), all 10 regular mobs spawn naturally in matching Overworld/cave/Nether biomes using conservative Minecraft-scaled weights below. Restricting dungeon-exclusive mobs strictly to dungeon `spawn_overrides` is deferred to S17–S22.

## S15 Regular Mobs (Post-Playtest Rework Balance)

| Mob | Tier | Size (W×H) | HP | Armor | Tough | Dmg | Behaviour & Key Drops |
|---|---|---|---|---|---|---|---|
| Sporeling | Common | `0.62×0.85` | 16 | 0 | 0 | 3 | rushes and bursts once into toxic spores (Nausea/Blindness, no block edits) |
| Skeleton Army | Common | `0.65×1.99` | 24 | 4 | 0 | 4 | coordinated pack/surround AI (bounded rally, no recursive spawning) |
| Bone Dog | Common | `0.75×0.90` | 32 | 2 | 0 | 5 | fast pack hound; circles target then performs ballistic leaping arcs |
| Boggart | Intermediate | `0.85×1.15` | 38 | 4 | 0 | 6 | explicit 5-phase burrow cycle (`SURFACED→TELEGRAPHING→SINKING→BURROWED→EMERGING`); no buried melee, zero block edits, drops Dead Forest material |
| Frog Warrior | Intermediate | `0.90×1.45` | 44 | 4 | 0 | 6 | armed swamp fighter with visible telescoping mouth tongue lash (`3` dmg + pull); drops Toad |
| Shadow Wizard | Dangerous | `0.65×2.15` | 52 | 4 | 0 | spells | casts real Fire Ball, Magic Missile, Freeze and Blinks away; drops Mana Dust |
| Ember Wizard | Dangerous | `0.70×2.20` | 72 | 6 | 0 | spells | fire-immune Nether spellcaster (distinct horned crown, coat & brazier halberd; NOT in `#mage_arena:nether_mobs`) |
| Thorn Treant | Dangerous | `1.35×3.25` | 95 | 6 | 0 | 9 | slow towering forest guardian; roots entangle (Slowness), `2.2×` weak to fire |
| Storm Hawk | Rare Elite | `1.10×0.90` (`2.85m` span) | 42 | 4 | 0 | 7 | true 3D flying predator (`FlyingMoveControl`/`FlyingPathNavigation`), orbits, dives, bounded wind-charge push (`1.15` horiz, `0.52` lift, cap `1.35`) |
| Crystal Golem | Rare Elite | `2.20×3.75` | 130 | 14 | 4 | 14 | towering monolith brute; reach `3.6`, shatters once at ≤35% HP (`r=5.5`, `10` dmg, `6` amethyst shards, hides crystal clusters) |
| Storm Ghast | Elite | 300 | — | — | — | — | Ghast quest only, fire-immune, reflects fireballs, **Freeze grounds it for 4 s**, killable with Dark Blast/Magic Missile/arrows |

## Vanilla Spawn Weight Comparison (S15)

Vanilla Java baseline weights in standard Overworld monster tables: **Creeper `100`**, **Zombie `95–100`**, **Skeleton `100`**, **Spider `100`**, **Enderman `10`**, **Witch `5`**. Nether Wastes: Zombified Piglin `100`, Ghast `50`, Piglin `15`, Magma Cube `2`, Enderman `1`. *(Note: vanilla Deep Dark disables normal hostile mob spawns — only the Warden spawns via shriekers — so Crystal Golem spawns naturally in Dripstone Caves and Lush Caves.)*

| Mob | Tier | Weight | Group | Ratio vs Creeper (`100`) | Biomes |
|---|---|---|---|---|---|
| Sporeling | Common | 45 | 2–3 | `0.45×` | Lush Caves, Dark Forest, Swamp, Mangrove Swamp |
| Skeleton Army | Common | 42 | 2–4 | `0.42×` | Dark Forest, Pale Garden |
| Bone Dog | Common | 35 | 1–2 | `0.35×` | Dark Forest, Pale Garden |
| Frog Warrior | Intermediate | 28 | 1–2 | `0.28×` | Swamp, Mangrove Swamp |
| Boggart | Intermediate | 24 | 1–2 | `0.24×` | Swamp, Mangrove Swamp, Dark Forest |
| Ember Wizard | Dangerous | 14 | 1–2 | `0.14×` | Nether Wastes, Basalt Deltas, Crimson Forest |
| Shadow Wizard | Dangerous | 12 | 1 | `0.12×` | `#minecraft:is_forest` |
| Thorn Treant | Dangerous | 10 | 1 | `0.10×` | `#minecraft:is_forest` |
| Storm Hawk | Rare Elite | 6 | 1–2 | `0.06×` | Overworld (terrain spawn, takes flight) |
| Crystal Golem | Rare Elite | 5 | 1 | `0.05×` | Dripstone Caves, Lush Caves (Deep Dark blocked by vanilla rules) |

## Bosses (immunities in 06; built together with their dungeon)
| Boss | HP | Dungeon | Notes |
|---|---|---|---|
| Ancient Treant | 200 | Hollow Titan Oak (Flag 1) | |
| Toad King | 280 | Sunken Toad Temple (Flag 2) | long tongue |
| Prism Guardian | 400 | Crystal Cathedral (Flag 3) | weakness changes with beam colour |
| Ember Warlock | 350 | Lava Castle (Flag 4) | Nether |
| Lich | 600 | Mausoleum (Flag 5) | 3 phases: summon skeleton wave, energy burst, enrage rapid spells |
| Myconid Queen | 250 | Spore Warren (optional mini-boss) | |
| Storm Sovereign | 450 | Storm Citadel (optional mini-boss) | |

Frogs (Frog Bog creatures) are vanilla-like hazards: hostile/neutral in swamps, nerfed, source of Toad. Boggarts drop Dead Forest crafting material.
