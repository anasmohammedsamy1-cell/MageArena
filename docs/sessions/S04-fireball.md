# S04 — Fire Ball (hero spell, levels I–III)
**Read:** spec 05 (Fire Ball row), 06, 07 (Creeper power table), 08 (armor rank bonus), 04.

## Goal
The starter spell, fully featured, as the template for all later spells.

## Tasks
- Arcing projectile with glowing ring sprites; impact explosion FX per level (I: small rings; II: radius up, second ring, light screen shake; III: bigger rings, stronger glow, stronger shake, cooldown x0.8).
- Sand and red sand -> glass in radius 2.5 / 3.4 / 4.4; ignite flammables; melt snow/ice; ignore obsidian/deepslate/bedrock; respect `mobGriefing` (no blocks changed, damage only), respect protected areas and the per-cast block cap.
- Creeper hit -> explosion power 8 / 10 / 12 (+0.1 per Arcane Rank point, up to +2, cap 16), honoring `mobGriefing`. TNT ignites instantly. Charged Creeper handled sanely (stacking limited by the cap).
- Burn 5 s on mobs; 16 HP direct damage; Nether mobs immune (tag), bosses 50%; caster takes 70% less damage from own blast; thaws Freeze (hook for S06).
- Starter: crafting the Spell Book teaches Fire Ball. Advancement hook for "Apprentice" (10 casts) and "First Boom" (Creeper) counters (the advancement tab itself arrives in S25).
- Voice phrase `fire ball` wired in keywords.
- GameTests for each interaction rule.

## Acceptance
Manual checklist: each level, Creeper, TNT, sand->glass, snow melt, Nether mob immunity, boss reduction, mobGriefing off, self-damage reduction, FPS at max FX.

## Out of scope
Co-op fusion (S10).
