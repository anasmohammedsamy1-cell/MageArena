# 04 — Spell Book presentation (client VFX, must feel great)

- The book **floats in front of the chest** (tilted ~15 degrees toward the player), gentle bobbing (sine, 0.02 block), soft glow in the colour of the current page. The player's main hand hovers **above** the book with faint `enchant`/`end_rod` motes. Third person: same floating book beside the player (entity-style render).
- Cast sequence (~0.8 s): (1) recognition flash (0–0.15 s), (2) pages **flip rapidly** to the spell's page with paper-flutter sound and small paper particles (0.15–0.5 s), (3) charge: page ignites, energy gathers above the book, hand dips slightly (0.5–0.7 s), (4) release **from the book** (not from the eyes), camera kick scaled by spell power (0.7–0.8 s), (5) recoil settle, cooldown glow starts.
- Each spell has its own palette, charge VFX, release VFX, impact VFX and layered SFX (cast / travel / impact). Level II and III add rings, glow and shake as described per spell. Blocky Vanilla-style models for entities, strong particle/sound identity for magic.
- Pages show cooldown by dimming; fizzles show a burnt-edge puff.
- Screen shake: only for the caster and players within radius, scaled by level, disabled by `reduceMotion`.

## Per-spell identity (palette / cast VFX / impact VFX / sound)
| Spell | Palette | Cast VFX | Impact VFX | Sound |
|---|---|---|---|---|
| Fire Ball | orange/red | sparks + flame around page | explosion + shards + smoke | deep whoosh + crackle |
| Freeze | icy blue | cold mist + crystals | rapid crystallization + steam | glass chime |
| Worm Hole | purple/green | swirl | portal swirl | void hum |
| Magic Missile | dark purple | 3 glows | small non-damaging sparkle on hit (no blast) | light whistle |
| Thunderbolt | white/electric blue | sparks | screen flash + electric arcs | heavy thunder |
| Dark Blast | black/purple | dark charge | beam + shake | low roar |
| Divine Light | gold | feathers/motes | pillar of light | soft choir |
| DOOM | black/red | space distortion | pull + shake | heartbeat pulse |
| Others (Pixie Dust, Polymorph, Sticky Tongue, Dragon's Breath, Wisp, Rock, Blink, Bubble) | choose a distinct palette each | | | |

Implementation note (later phase for shaders): custom particles and render layers first; screen distortion shaders are a later phase.
