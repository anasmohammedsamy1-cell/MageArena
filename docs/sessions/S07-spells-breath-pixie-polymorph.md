# S07 — Dragon's Breath, Pixie Dust, Polymorph
**Read:** spec 05 (those rows), 06, 04.

## Tasks
- **Dragon's Breath**: purple cone 2/3/4 s, ~10 HP total in ticks, wider at II, lingering cloud 4 s, damage pool lingers at III.
- **Pixie Dust**: Speed I + Slow Falling 6 s (10 s at II with a trail that heals allies), blinds nearby hostile mobs 2 s, III 3 s controlled hover (gravity off, safe fall).
- **Polymorph**: sheep-ification r=5/8/12, 8/12/12 s; original model hidden, sheep model with same hitbox, **friends included**, damage breaks it (III: break delay 1 s), transformed player can still use the book and cast (after re-selecting the book), **bosses immune**; robust restore on logout/death/dimension change/server restart; no crash if the entity is removed mid-effect.
- Final FX/SFX per spec 04, all three levels.
- Voice phrases `dragon's breath` (accept `dragon breath` as alias only if tests show it is safe), `pixie dust`, `polymorph`.
- GameTests for each rule.

## Acceptance
Checklist per spell and level; Polymorph edge cases (death, logout, dimension change, boss); hover cannot be abused (config cap).
