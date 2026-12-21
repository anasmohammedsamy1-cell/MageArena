# S03 — Spell Book presentation and VFX/SFX framework
**Read:** spec 01, 04, 02 (2.2 cooldown display), 05 (Magic Missile).

## Goal
The signature visual: floating book, flipping pages, cinematic casts.

## Tasks
- Spell Book item and a custom first-person renderer: book floats in front of the chest tilted ~15 deg, gentle bobbing, glow in the current page colour, main hand hovering above the book with faint motes. Third-person floating book entity-style rendering. Must not break vanilla hand rendering for other items.
- Cast animation sequence (~0.8 s) exactly as spec 04: recognition flash, rapid page flip to the target page (paper sound + paper particles), charge, release from the book, camera kick, recoil, cooldown dimming on the page.
- Reusable FX framework: particle types, ring/helix/sphere emitters, screen shake service (scaled, radius-based, respects `reduceMotion`), layered sound events (cast/travel/impact), per-spell palette definitions, per-level FX tiers (I base, II extra ring + light shake, III bigger rings + strong glow + strong shake), particle budget + LOD.
- Server-to-client FX packets carry only ids and parameters; client plays them.
- Fizzle animation (burnt-edge puff).
- Replace Magic Missile's simple FX with the final look to prove the framework.
- Dev command `/mage fx <spell> <level>` to preview without casting.
- Replace the S02 temporary "book active" flag with the real book state.

## Acceptance
Book looks and animates as specified in first and third person; FPS stays reasonable at max particles; FX scale visibly from I to III.

## Out of scope
Other spells' final FX (they come with their sessions).
