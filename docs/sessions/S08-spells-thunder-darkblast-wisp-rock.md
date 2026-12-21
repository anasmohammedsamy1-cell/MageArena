# S08 — Thunderbolt, Dark Blast, Wisp, Rock + scroll/binding service
**Read:** spec 05 (5.2 rows), 02 (2.3, 2.4), 06, 04.

## Tasks
- **Thunderbolt**: real `LightningBolt` at target spot (~20 HP), vanilla conversions apply (Creeper charged, villager->witch, pig->zombified piglin), thaws Freeze, blocked by roofs; bound level II/III = multi-strike.
- **Dark Blast**: long narrow instantaneous beam, pierces mobs and weak blocks (not obsidian/bedrock, within the block cap), ~30 HP, knocks the caster back; thicker beam at higher levels.
- **Wisp**: slow light flame seeking the nearest living target in a big radius, marks Glowing 30 s; higher levels track several.
- **Rock**: stone pillar 3x3x6, climbable, 25 s, shatters faster if hit, lifts mobs above it (uses the temporary block system); higher levels several pillars.
- **Scroll item** per page spell: single use, no mana, level I, consumed; cast by voice while holding it. **Binding service** (API only): bind 3 pages of one spell permanently (first time), later binds feed spell levels; the Binding Table block arrives in S12.
- Final FX/SFX per spec 04.
- Voice phrases `thunderbolt` (and `thunder` alias), `dark blast`, `wisp`, `rock`; stricter thresholds for short words, tested with the offline harness.
- GameTests.

## Acceptance
Checklist per spell; scrolls consume correctly and cannot be duplicated; thaw interaction with Freeze verified.
