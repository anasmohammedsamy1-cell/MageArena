# S15 — Regular mobs and natural spawning
**Read:** spec 10, 06, 05 (Shadow Wizard casts player spells), 09 (drops/Toad).

## Tasks
- Entities with blocky vanilla-style models, animations, sounds, goals/AI exactly per spec 10: Shadow Wizard (casts Fire Ball/Magic Missile/Freeze via the spell engine, Blinks away when approached, drops Mana Dust), Ember Wizard (fire-resistant variant), Skeleton Army variant (pack/surround AI), Bone Dog (fast, circles then leaps), Boggart (pops from mud, strikes, burrows), Frog Warrior (tongue lash, drops Toad), Thorn Treant (slow, roots entangle, fire-weak), Sporeling (rushes and bursts into spores), Crystal Golem (armored, shatters at low HP), Storm Hawk (dive attacks, wind push).
- **Natural spawning**: biome spawn tables and structure `spawn_overrides` so mobs keep spawning like cows/sheep/blazes (never one-time placement); spawn restrictions per mob, mob caps, light/biome rules from spec 10 "Where".
- Loot tables, spawn eggs for testing, datagen, lang keys.
- Nether-mob tag respected for any mob in the Nether; Ember Wizard resistances.
- Frog hazard behaviour in swamps (hostile/neutral, nerfed) and Toad source.
- Bosses are NOT built here (they come with their dungeons).

## Acceptance
Spawn eggs for each mob; natural spawning observed in the correct biomes; no performance issues from AI; spells cast by Shadow Wizards behave per rules (bosses/immunities included).
