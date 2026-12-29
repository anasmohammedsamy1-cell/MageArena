# MageArena — New Spell Balance Specification (Balance Overhaul v1)

Dedicated balance overhaul across all **16 spells** and **3 levels (I/II/III)** without modifying global level multipliers (`spells.levels`), voice calibration (`v5`), or DOOM's tick-0 pull fix.

---

## 1. Power Hierarchy (8 Axes + Tier Assignment)

| Spell | Tier | Primary Role | Burst | Sustained | Area Denial | CC | Mobility | Defense | Team Support | Terrain |
|---|---|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| `doom` | **S** | Apex area-control vortex | ●● | ●●●● | ●●●●● | ●●●●● | — | — | — | — |
| `thunderbolt` | **S** | Apex sky-bolt burst & conversion | ●●●●● | — | ●●● | — | — | — | — | ●● |
| `dark_blast` | **A** | High-impact piercing line beam | ●●●● | — | ●● | — | — | — | — | ●●●● |
| `fire_ball` | **A** | Versatile burst AoE & crater | ●●●● | ● | ●●● | — | — | — | — | ●●●● |
| `bubble` | **A** | Anti-spell / DOOM counter shield | — | — | — | — | — | ●●●●● | — | — |
| `dragons_breath` | **B** | Sustained cone + lingering zone | ● | ●●●● | ●●●● | — | — | — | — | — |
| `freeze` | **B** | Lock-down CC & portal counter | ● | — | ●●● | ●●●● | — | — | ● | ●● |
| `magic_missile` | **B** | Reliable auto-aim finisher | ●● | — | — | — | — | — | — | — |
| `polymorph` | **B** | Wide non-lethal mob disruption | — | — | ●●● | ●●●● | — | ● | — | — |
| `rock` | **B** | Cover pillars & DOOM anchor | — | — | ●● | ● | — | ●●●● | ●● | ●●●● |
| `divine_light` | **Utility** | AoE heal & anti-undead beam | ●● (undead) | — | ●● | — | — | — | ●●●●● | — |
| `worm_hole` | **Utility** | Team linked teleport portals | — | — | — | — | ●●●●● | — | ●●●● | — |
| `pixie_dust` | **Utility** | Buff, blind, heal trail, flight | — | — | — | ● | ●●●●● | ●● | ●●● | — |
| `sticky_tongue` | **Utility** | Pull / disarm / grapple | — | — | — | ●●● | ●●● | — | — | — |
| `blink` | **Utility** | Instant escape / reposition | — | — | — | — | ●●●●● | ●● | — | — |
| `wisp` | **Utility** | Long-range scouting & reveal | — | — | — | — | — | — | ●●●● | — |

---

## 2. Balance Strategy

- **Global multipliers stay untouched:**
  - Level I: `dmg ×1.00, area ×1.00, mana ×1.00, cd ×1.00`
  - Level II: `dmg ×1.50, area ×1.35, mana ×1.25, cd ×1.00`
  - Level III: `dmg ×2.00, area ×1.75, mana ×1.50, cd ×0.80`
- **Targeted spell-specific overrides** (`-1` falls back to global multiplier) resolved through a single pure helper: `com.magearena.spell.SpellBalance`.
- **Hard caps strictly enforced:** damage multiplier `≤ ×4.0`, explosion power `≤ 16`, mana cost `≤ 200`, cooldown multiplier `≥ ×0.5`.

---

## 3. Before vs. After — All Changed Tunables

| Tunable Key | Old Default | New Default | Affected Levels | Reason & Expected Gameplay Impact |
|---|---:|---:|---|---|
| `spells.doom.cooldownSeconds` | `60.0` | **`50.0`** | I (`60→50s`), II (`60→50s`), III (`48→40s`) | Brings DOOM uptime into line with apex combat pacing while retaining 50% hard cap floor (`25.0s = 500t`). |
| `spells.doom.manaCostLevel2` | `113` (global) | **`100`** | II | Makes DOOM II castable at base `100` mana pool without armor lock-out. |
| `spells.doom.manaCostLevel3` | `135` (global) | **`115`** | III | Keeps apex commitment requiring mana gear while eliminating excessive punishment vs Fire Ball L3. |
| `spells.doom.damagePerSecond` | `6.0` | **`7.0`** | I (`30→35`), II (`45→52.5`), III (`60→70`) | Ensures DOOM's 5s vortex clearly outweighs burst alternatives in area threat (1.4/2.1/2.8 HP per pulse). |
| `spells.fireBall.manaCostLevel3` | `30` (global) | **`26`** | III only | Spell-specific L3 override requested by user; keeps L1 (`20`) and L2 (`25`) and global `×1.5` untouched. |
| `fx.fireballLevel3CoreScale` | *(implicit `1.0`)* | **`0.82`** | III core orb only | Visual-only tweak: scales L3 core `2.15F × 0.82 = 1.763F`. L1 (`0.80F`), L2 (`1.20F`), rings (`2.75F`), particles, explosion, crater, and hitboxes are **100% unchanged**. |
| `spells.magicMissile.damageMultLevel2` | `1.50` (global) | **`1.15`** | II | Stops count×damage double-scaling (`15.0→11.5 HP`). |
| `spells.magicMissile.damageMultLevel3` | `2.00` (global) | **`1.25`** | III | Stops zero-aim finisher from beating Fire Ball L3 dmg/mana (`28.0→17.5 HP`; `0.76` vs `1.23` dmg/mana). |
| `spells.thunderbolt.damageMultLevel2` | `1.50` (global) | **`1.15`** | II | Reduces 2-strike center overlap burst (`60→46 HP`, `23` per bolt). |
| `spells.thunderbolt.damageMultLevel3` | `2.00` (global) | **`1.25`** | III | Prevents 3-strike overlap from one-shotting 100 HP targets (`120→75 HP`, `25` per bolt). L1 stays `20 HP`. |
| `spells.darkBlast.manaCostLevel2` | `100` (global) | **`95`** | II | Slight cost relief matching single-shot piercing risk. |
| `spells.darkBlast.manaCostLevel3` | `120` (global) | **`105`** | III | Fixes extreme `120` mana spike above `baseMax=100` while preserving apex cost identity. |
| `spells.divineLight.manaCostLevel2` | `63` (global) | **`60`** | II | Relieves mana tax on high-CD (`40s`) team support beam. |
| `spells.divineLight.manaCostLevel3` | `75` (global) | **`70`** | III | Relieves mana tax on high-CD (`32s`) team support beam with 2s self-blind. |
| `spells.freeze.baseDamage` | `4.0` | **`5.0`** | I (`4→5`), II (`6→7.5`), III (`8→10`) | Modest chip-damage bump rewarding CC investment without entering burst tier. |

---

## 4. Unchanged Spells (Audited & Kept As-Is)

`worm_hole`, `sticky_tongue`, `dragons_breath`, `pixie_dust`, `polymorph`, `wisp`, `rock`, `blink`, and `bubble` already fit their role budgets and progression curves cleanly. Full values remain documented in `BASELINE.md` and verifiable live via `/mage balance_report`.

---

## 5. Complete Post-Overhaul Table (All 16 Spells × 3 Levels)

| Spell | L1 Mana / CD | L2 Mana / CD | L3 Mana / CD | Primary Effect (I / II / III) | Changed? |
|---|---|---|---|---|---|
| `magic_missile` | 15 / 6.0s | 19 / 6.0s | 23 / 4.8s | **6.0** / **11.5** / **17.5 HP** (3/5/7 auto-aim) | Yes (L2/L3 dmg mult) |
| `fire_ball` | 20 / 5.0s | 25 / 5.0s | **26** / 4.0s | 16.0 / 24.0 / 32.0 HP (+5s burn, L3 crater+homing) | Yes (L3 mana + L3 core scale) |
| `freeze` | 25 / 8.0s | 32 / 8.0s | 38 / 6.4s | **5.0** / **7.5** / **10.0 HP** (4/5/6s, single/3/6m) | Yes (base dmg) |
| `worm_hole` | 35 / 15.0s* | 44 / 15.0s* | 53 / 12.0s* | 60/120/250m range, 25/40/60s (*CD post-expiry) | No |
| `sticky_tongue` | 20 / 10.0s | 25 / 10.0s | 30 / 8.0s | 15/22/30m pull / disarm / tether | No |
| `dragons_breath` | 40 / 18.0s | 50 / 18.0s | 60 / 14.4s | 10/15/20 HP cone + 12 HP L3 pool | No |
| `pixie_dust` | 30 / 12.0s | 38 / 12.0s | 45 / 9.6s | 6/10/10s buff + blind / heal trail / flight | No |
| `polymorph` | 45 / 25.0s | 57 / 25.0s | 68 / 20.0s | r=5/8/12m sheep, 8/12/12s | No |
| `thunderbolt` | 60 / 20.0s | 75 / 20.0s | 90 / 16.0s | 1×20 / **2×23 (46)** / **3×25 (75)** HP | Yes (L2/L3 dmg mult) |
| `dark_blast` | 80 / 25.0s | **95** / 25.0s | **105** / 20.0s | 30 / 45 / 60 HP beam (28/37.8/49m) | Yes (L2/L3 mana) |
| `wisp` | 25 / 25.0s | 32 / 25.0s | 38 / 20.0s | 1/2/3 wisps, 30s Glowing (L3 30m sweep) | No |
| `rock` | 35 / 25.0s | 44 / 25.0s | 53 / 20.0s | 1/2/3 pillars (3×3×6), 25s, 75% DOOM resist | No |
| `divine_light` | 50 / 40.0s | **60** / 40.0s | **70** / 32.0s | Heal 12 HP / undead 12/18/24 HP | Yes (L2/L3 mana) |
| `blink` | 20 / 10.0s | 25 / 10.0s | 30 / 8.0s | 12 / 16 / 14×2m teleport | No |
| `doom` | 90 / **50.0s** | **100** / **50.0s** | **115** / **40.0s** | **35.0** / **52.5** / **70.0 HP** (5s, r=6/8/10.5m) | Yes (CD, DPS, L2/L3 mana) |
| `bubble` | 55 / 40.0s | 69 / 40.0s | 83 / 32.0s | 30/45/60 HP absorb, 8/11/14s, L3 reflect | No |

---

## 6. Hard-Cap Verification Summary

- Max effective mana cost across all 16 spells × 3 levels: **`115`** (`≤ 200` cap)
- Max effective damage multiplier across all defaults: **`×2.00`** (`≤ ×4.0` cap)
- Lowest effective cooldown multiplier across all defaults: **`×0.80`** (`≥ ×0.5` floor; DOOM floor verified at `500 ticks = 25.0s`)
- Max explosion power (Creeper escalation): **`16`** (unchanged)

---

## 7. Fire Ball Level III Visual Isolation Confirmation

Only `FireBallManager.coreScaleForLevel(spellLevel, rootCfg.fx.fireballLevel3CoreScale)` (called from `spawnDisplays` and `updateDisplays` for `fb.coreDisplay`) applies `fx.fireballLevel3CoreScale = 0.82`.
- Level I core: **`0.80F`** (unchanged)
- Level II core: **`1.20F`** (unchanged)
- Level III core: **`2.15F × 0.82 = 1.763F`**
- Level III ring display: **`2.75F`** (unchanged)
- `FireBallVisualClient`, particles, glow, sparks, smoke, explosion, crater (`r=3.2`), damage (`16/24/32`), and collision (`hitMargin=0.45`): **100% unchanged**
