# 07 — Co-op fusion (multiplayer)

- Trigger: two players within **2 blocks** of each other cast the **same** spell within 1.0 s 🔧. Both pay mana and start cooldown.
- Result: one fused spell with **effective level = level A + level B** (max 6). Example: 1 + 3 = 4. Multipliers extend the table: IV x2.5, V x3.0, VI x3.5 (area similar), capped by the global x4 damage cap. Creeper explosion by effective level: 8, 10, 12, 14, 16 (cap 16). Fused VFX: both casters' rings interlock, extra ring per level above III.
- Different spells within the 1.0 s window and 2 blocks: they **do not merge**. The two projectiles/beams **orbit each other** (helix) and each applies its **own original power** to mobs, but with **area radius x1.5**.
- Fusion applies to damage/area spells: Fire Ball, Freeze, Magic Missile, Dragon's Breath, Thunderbolt, Dark Blast, Rock, Divine Light, DOOM. Utility spells (Blink, Worm Hole, Pixie Dust, Bubble, Wisp) never fuse.
