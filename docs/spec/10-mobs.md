# 10 — Mobs

All mod mobs use **natural spawning** (biome spawn tables and structure `spawn_overrides`, like cows/sheep/blazes in a fortress), not one-time placement at world creation. Vanilla-style blocky models, unique animations and AI per mob; each mob has its own combat behaviour. HP 🔧.

| Mob | HP | Where | Behaviour |
|---|---|---|---|
| Shadow Wizard | 40 | Lava Castle area, Storm Citadel, ruins | casts the player's spells (Fire Ball, Magic Missile, Freeze), Blinks away when approached; drops Mana Dust |
| Ember Wizard | 55 | Lava Castle (Nether) | fire-resistant Shadow Wizard variant |
| Skeleton Army (variant) | 20 | Mausoleum/Catacombs | pack AI, surround, spawn in groups |
| Bone Dog | 30 | Catacombs | fast, circles then leaps |
| Boggart | 25 | Dead Forest mud mounds | pops out of mud, strikes, burrows back |
| Frog Warrior | 30 | Sunken Toad Temple, swamps | armed frog, tongue lash, drops Toad |
| Thorn Treant | 60 | Hollow Titan Oak, forests | slow, roots entangle (Slowness), weak to fire |
| Sporeling | 12 | Spore Warren, mushroom areas | rushes and bursts into spores (Nausea/Blindness) |
| Crystal Golem | 80 | Crystal Cathedral | armored, shatters into shards when low |
| Storm Hawk | 24 | Storm Citadel | dive attacks, pushes with wind |
| Storm Ghast | 300 | Ghast quest only | elite, not a boss, fire-immune, reflects fireballs, **Freeze grounds it for 4 s**, killable with Dark Blast/Magic Missile/arrows |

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
