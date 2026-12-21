# S06 — Freeze, Worm Hole, Sticky Tongue
**Read:** spec 05 (those rows), 06, 04, 02 (levels).

## Tasks
- **Freeze**: non-boss mobs/players frozen 4/5/6 s (AI off, no movement), temporary ice cage in air blocks only (restored after, no drops), water adjacent -> frosted ice temporarily, pulse r=3 (II), frost nova r=6 + ground frost (III). Thawed by Fire Ball (S04 hook) and Thunderbolt (hook for S08). **Bosses completely unaffected** with the chat message. Works on all non-boss mobs including Raiders.
- **Worm Hole**: two-word flow ("worm" then "hole" within 5 s), portal entities with swirl FX, anything may pass (players, mobs, projectiles at II+), not allowed inside flag dungeons and Obsidian Fortress (structure tag), Freeze closes portals, range/duration per level (60/120/250 blocks; 25/40/60 s), allies get Speed on exit at III. Cooldown 15 s after expiry.
- **Sticky Tongue**: pull toward caster, range 15/22/30, bosses not pulled, II pulls dropped items and disarms mob-held items, III **grapples to blocks** (swing). Works with Freeze (frozen target pulled).
- Final FX/SFX per spec 04 identity table, all three levels.
- Voice phrases `freeze`, `worm`+`hole`, `sticky tongue`.
- GameTests for each rule.

## Acceptance
Checklist covering each spell at each level, ice cage restore, boss immunity message, portal in forbidden structure, grapple physics sanity, mobGriefing/protected-area behaviour.
