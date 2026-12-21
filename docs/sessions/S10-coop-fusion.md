# S10 — Co-op fusion
**Read:** spec 07, 05, 02 (2.3 caps), 04.

## Tasks
- Detect two players within 2 blocks casting the **same** spell within 1.0 s. Both pay mana and start cooldown.
- Effective level = A + B (max 6) with extended multipliers IV x2.5, V x3.0, VI x3.5, global x4 damage cap, explosion powers 8/10/12/14/16 (cap 16). Interlocking-ring FX, extra ring per level above III.
- Different spells in the window: they orbit each other (helix), each with its **own** power, area x1.5, no merging.
- Fusion only for damage/area spells (Fire Ball, Freeze, Magic Missile, Dragon's Breath, Thunderbolt, Dark Blast, Rock, Divine Light, DOOM). Utility spells excluded.
- Chat message on fusion success. Tests for window/distance edge cases, caps, mana charging, simultaneous casts from three players (only pair up two).
- Performance check of a max-level fused Fire Ball chain.

## Acceptance
Two-player test (or simulated players in a GameTest): same-spell fusion 1+3 = 4; different-spell orbit; caps respected.
