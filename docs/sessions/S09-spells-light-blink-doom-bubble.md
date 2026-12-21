# S09 — Divine Light, Blink, DOOM, Bubble
**Read:** spec 05 (5.2 rows), 06, 04.

## Tasks
- **Divine Light**: sky beam r=4, heals 12 HP to everyone inside (enemies too; undead hurt instead), blinds caster 2 s; wider at higher levels.
- **Blink**: teleport 12 blocks along look direction through walls/floors, safe-landing validation (never inside blocks, never void), near-silent, green-grey smoke at the destination; level III two hops/longer.
- **DOOM**: black-hole hazard 5 s pulling and hurting everything inside (friendly fire), Bubble and Rock resist it, cooldown reduction capped at 50%; stronger/bigger at higher levels; server-load-safe pull (entity count cap).
- **Bubble**: protective sphere 8 s absorbing damage and DOOM; reflects projectiles at III.
- Final FX/SFX per spec 04 (DOOM: space distortion via particles/render layers; shader distortion is a later phase).
- Voice phrases `divine light`, `blink`, `doom`, `bubble` with strict thresholds.
- GameTests.

## Acceptance
Checklist per spell; no teleport exploits (protected areas/forbidden structures per rule); DOOM performance with many entities.

## CHECKPOINT 2 (after S10)
Playtest all 16 spells, fusion included, voice reliability per spell.
