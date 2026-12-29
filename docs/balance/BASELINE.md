# MageArena — Spell Balance Baseline Audit

Generated from the **effective runtime implementations** (not spec comments alone) before applying the balance overhaul.

- **Minecraft / Fabric:** 26.4.1 / Loader 0.20.1 / Fabric API 0.170.0+26.4.1
- **Global level multipliers (`spells.levels`):**
  - **Level I:** damage `×1.00`, area `×1.00`, mana `×1.00`, cooldown `×1.00`
  - **Level II:** damage `×1.50`, area `×1.35`, mana `×1.25`, cooldown `×1.00`
  - **Level III:** damage `×2.00`, area `×1.75`, mana `×1.50`, cooldown `×0.80`
- **Mana pool context (`mana`):** `baseMax = 100`, `cap = 200`, `regenPerSecond = 3`
  - Any spell costing **> 100 mana** cannot be cast without Arcane Rank armor bonuses.
- **Hard caps (`combat`):**
  - Damage multiplier cap: `×4.0`
  - Explosion power cap: `16`
  - Mana cost cap: `200`
  - Cooldown multiplier floor: `×0.5` (enforced globally in `CooldownMath` / `ConfigValidator` and redundantly in `DoomMath.HARD_COOLDOWN_FLOOR`)
- **Runtime rounding:**
  - `ManaMath.manaCost(base, mult)` = `ceil(base * mult - 1e-9)`
  - `CooldownMath.cooldownTicks(baseSeconds, mult, floor)` = `round(baseSeconds * max(mult, floor) * 20)`

---

## 1. Full 16-Spell Baseline Matrix (Effective Runtime Values)

| Spell | Category | Base Mana | Base CD | L1 Mana / CD | L2 Mana / CD | L3 Mana / CD | Primary Effect (I / II / III) | Area / Range (I / II / III) | Dur (I / II / III) | Scaling Notes |
|---|---|---:|---:|---|---|---|---|---|---|---|
| `magic_missile` | Burst / Auto-Aim | 15 | 6.0s | 15 / 6.0s | 19 / 6.0s | 23 / 4.8s | 3×2.0 = **6.0** / 5×3.0 = **15.0** / 7×4.0 = **28.0 HP** | 24m auto-target | — | **DOUBLE-SCALES** (count AND dmg/missile = 4.67× jump I→III) |
| `fire_ball` | Burst / AoE / Terrain | 20 | 5.0s | 20 / 5.0s | 25 / 5.0s | 30 / 4.0s | **16.0** / **24.0** / **32.0 HP** (+5s burn) | r=2.5 / 3.4 / 4.4m (+0.5 pad) | 5s burn | Splash 0.65× falloff, Creeper 8/10/12 (cap 16), L3 homing + crater r=3.2 |
| `freeze` | CC / Area Denial | 25 | 8.0s | 25 / 8.0s | 32 / 8.0s | 38 / 6.4s | **4.0** / **6.0** / **8.0 HP** | single / r=3.0 / r=6.0m (32m ray) | 4 / 5 / 6s | Ice cage, closes Worm Hole portals, ground frost |
| `worm_hole` | Mobility / Team Support | 35 | 15.0s* | 35 / 15.0s* | 44 / 15.0s* | 53 / 12.0s* | Linked portal pair | 60 / 120 / 250m | 25 / 40 / 60s | *CD starts **after expiry or Freeze closure** |
| `sticky_tongue` | CC / Mobility / Utility | 20 | 10.0s | 20 / 10.0s | 25 / 10.0s | 30 / 8.0s | Pull / disarm / grapple | 15 / 22 / 30m | L3 1.15s hold | L2 pulls items; L3 sustained tether/grapple |
| `dragons_breath` | Sustained / Area Denial | 40 | 18.0s | 40 / 18.0s | 50 / 18.0s | 60 / 14.4s | Cone **10** / **15** / **20 HP** (5.0 DPS) + L3 pool **12 HP** | 8 / 10 / 11m cone; 2.5/3.5/4.5m cloud | 2 / 3 / 4s + 4s cloud | L3 max total 32 HP if enemy stands still 8s |
| `pixie_dust` | Mobility / Team Support | 30 | 12.0s | 30 / 12.0s | 38 / 12.0s | 45 / 9.6s | Speed + Slow Fall + 2s blind; L2+ heal trail; L3 flight | 6m blind; 2.5m trail | 6 / 10 / 10s | L3 0.5× air flight / 3.0× ground speed + 4s safe fall |
| `polymorph` | CC / Disruption | 45 | 25.0s | 45 / 25.0s | 57 / 25.0s | 68 / 20.0s | Turns mobs to sheep | r=5 / 8 / 12m | 8 / 12 / 12s | L3 adds 1s damage-break delay |
| `thunderbolt` | Burst / AoE / Conversion | 60 | 20.0s | 60 / 20.0s | 75 / 20.0s | 90 / 16.0s | 1×20 = **20** / 2×30 = **60** / 3×40 = **120 HP** (overlap) | r=3.0m (spread 2.4m); 36/48.6/63m range | 6t stagger | **DOUBLE-SCALES** (strikes AND dmg/strike = 6× overlap jump I→III) + L3 fire |
| `dark_blast` | Burst / Piercing / Terrain | 80 | 25.0s | 80 / 25.0s | 100 / 25.0s | **120** / 20.0s | **30.0** / **45.0** / **60.0 HP** | 28/37.8/49m; w=0.6/1.15/1.85m | instant | Breaks ≤64 weak blocks; **L3 costs 120 > baseMax 100** |
| `wisp` | Utility / Scouting | 25 | 25.0s | 25 / 25.0s | 32 / 25.0s | 38 / 20.0s | 1 / 2 / 3 Glowing wisps | 36m search; L3 30m sweep (32 mobs) | 30s Glowing | Utility scouting spell paying full mana scaling |
| `rock` | Defense / Terrain | 35 | 25.0s | 35 / 25.0s | 44 / 25.0s | 53 / 20.0s | 1 / 2 / 3 pillars (3×3×6) | 20m range | 25s | Grants 75% DOOM damage & pull resistance |
| `divine_light` | Support / Anti-Undead | 50 | 40.0s | 50 / 40.0s | 63 / 40.0s | 75 / 32.0s | Heal **12/12/12 HP** (flat); Undead **12/18/24 HP** | r=4.0 / 5.5 / 7.0m (20m range) | 2s self-blind | Heal ignores level; high 40s CD |
| `blink` | Mobility | 20 | 10.0s | 20 / 10.0s | 25 / 10.0s | 30 / 8.0s | Instant teleport | 12 / 16 / 14×2m | L3 6t hop delay | Clean escape/reposition tool |
| `doom` | Apex Area Control | 90 | **60.0s** | 90 / **60.0s** | **113** / **60.0s** | **135** / **48.0s** | **30** / **45** / **60 HP** total (6/9/12 DPS) | r=6.0 / 8.0 / 10.5m (20m range) | 5.0s (25 pulses) | Pull 0.22/0.32/0.44; friendly fire; **L2 & L3 > baseMax 100** |
| `bubble` | Defense / Anti-Spell | 55 | 40.0s | 55 / 40.0s | 69 / 40.0s | 83 / 32.0s | Absorb **30** / **45** / **60 HP** | r=2.6m reflect (L3) | 8 / 11 / 14s | Full DOOM immunity; L3 reflects projectiles (max 2, 1.1×) |

---

## 2. Combat Efficiency Comparison (Damage Spells at Level III)

| Spell (Level III) | Mana | Cooldown | Total Single-Target DMG | DMG / Mana | DMG / Sec (CD-avg) | Target Mode |
|---|---:|---:|---:|---:|---:|---|
| `fire_ball` L3 | 30 | 4.0s | **32.0** (+burn, crater) | **1.067** | **8.00** | Crosshair-locked homing + AoE r=4.4m |
| `magic_missile` L3 | 23 | 4.8s | **28.0** | **1.217** | **5.83** | Full auto-aim (zero aim required) |
| `thunderbolt` L3 | 90 | 16.0s | **40.0** (1 bolt) / **120.0** (3 overlap) | 0.444 / **1.333** | 2.50 / **7.50** | Open-sky raycast + fire |
| `dark_blast` L3 | 120 | 20.0s | **60.0** | 0.500 | 3.00 | Piercing beam (49m, blocks broken) |
| `dragons_breath` L3 | 60 | 14.4s | **20.0** cone (+12.0 pool) | 0.333 (0.533) | 1.39 (2.22) | Sustained frontal cone + cloud |
| `doom` L3 | **135** | **48.0s** | **60.0** (over 5s) | **0.444** | **1.25** | Stationary vortex (friendly fire) |

---

## 3. Deep-Dive: Fire Ball vs DOOM

### Fire Ball Package (Baseline)
- **Cost & uptime:** `20 / 25 / 30` mana, `5.0 / 5.0 / 4.0s` CD. Can cast **3× L3 Fire Balls** before running out of a `100` base mana pool and **12×** inside one DOOM L3 cooldown.
- **Damage & utility:** `16 / 24 / 32 HP` direct + 5s burn + 0.65× splash inside `r=2.5/3.4/4.4m` (+0.5m padding), sand→glass, snow/ice melt, TNT ignition, Creeper escalation `8/10/12` (cap 16), boss `0.5×`, Nether immune, self-damage `-70%`.
- **Level III package:** Straight homing (`0.28 b/t`, `18°/t`, `32m` lock) + TNT-style crater (`r=3.2`, `level3BreakBlocks=true`).
- **Level III visual scale (`FireBallManager.java`):** `coreScaleForLevel(3) = 2.15F` × `fx.fireballScale (1.0)` (L1=`0.80F`, L2=`1.20F`). Ring display=`2.75F × fx.fireballScale`.

### DOOM Package (Baseline)
- **Cost & uptime:** `90 / 113 / 135` mana, `60.0 / 60.0 / 48.0s` CD (hard 50% CD cap floor). L2 and L3 **cannot even be cast at `baseMax = 100`** without Arcane Rank armor.
- **Damage & control:** `5.0s` duration, `25` pulses (`pulseIntervalTicks = 4`). `damagePerPulse = (6.0 * mult) / 5.0 = 1.2 / 1.8 / 2.4 HP` → total **`30 / 45 / 60 HP`** (`6 / 9 / 12 DPS`). Radius `6.0 / 8.0 / 10.5m`, inward pull `0.22 / 0.32 / 0.44`.
- **Drawbacks:** Friendly fire intentional, `48s` wait at L3 (12× Fire Ball L3!), completely negated by `Bubble`, 75% resisted by `Rock`.
- **Why Fire Ball L3 felt vastly stronger:** Fire Ball L3 delivered over **half** of DOOM L3's total damage instantaneously with homing + crater at **22% of the mana** and **8% of the cooldown**, while DOOM L2/L3 were gated behind >100 mana and 60s/48s cooldowns.

---

## 4. Documented Imbalances & Code/Spec Discrepancies Found

1. **DOOM over-punished on cooldown & mana scaling** (`60/60/48s`, `90/113/135` mana) for a `30/45/60 HP` vortex over 5s with intentional friendly fire and hard counters (`Bubble`, `Rock`).
2. **Fire Ball L3** is slightly over-taxed in mana relative to its desired role transition once re-tuned (`30` mana → user requested ~`26` via spell-specific override), and its L3 core orb (`2.15F`) visually dwarfs surrounding FX relative to its hitbox/ring (`2.75F`).
3. **Magic Missile double-scales** (`missilesLevel` 3/5/7 × global `damageLevel` 1/1.5/2 = `6 → 15 → 28 HP`), out-damaging Fire Ball L3 per mana (`1.217` vs `1.067`) with zero aiming required.
4. **Thunderbolt double-scales on overlap** (`strikesLevel` 1/2/3 × global `damageLevel` 1/1.5/2 = `20 → 60 → 120 HP` theoretical center overlap since `strikeSpreadRadius=2.4 < strikeRadius=3.0`).
5. **Dark Blast L3** hits `120` mana (`> baseMax 100`), making the single-beam spell uncastable without high armor rank.
6. **Freeze** deals only `4 / 6 / 8 HP` for `25 / 32 / 38` mana.
7. **Divine Light** has a flat `12 HP` heal across all three levels and pays `50 / 63 / 75` mana on a `40 / 40 / 32s` cooldown with a `2s` caster blind.
