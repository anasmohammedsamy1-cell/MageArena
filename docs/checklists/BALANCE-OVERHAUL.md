# Manual Playtest Checklist — Spell Balance Overhaul (v1)

## Step 1 — Install the Jar
1. Download the release jar built by **GitHub Actions CI** for this commit (remove any older Mage Arena jars from `mods/`).
2. Confirm Minecraft **26.4.1**, Fabric Loader **0.20.1**, Fabric API **0.170.0+26.4.1**, Java **25**.
3. Create a test world with **cheats enabled** (needed for OP dev commands).

## Step 2 — Verify `/mage balance_report`
- [ ] Run `/mage balance_report` — confirm all 16 spells print cleanly with L1/L2/L3 mana & cooldowns.
- [ ] Run `/mage balance_report fire_ball` — confirm L1 `20m/5.0s`, L2 `25m/5.0s`, L3 `26m/4.0s`, and `L3 visual core mult=0.82 (core=1.763, ring=2.75 unchanged)`.
- [ ] Run `/mage balance_report doom` — confirm L1 `90m/50.0s`, L2 `100m/50.0s`, L3 `115m/40.0s`, `35.0 / 52.5 / 70.0 HP`.
- [ ] Run `/mage balance_report magic_missile`, `/mage balance_report thunderbolt`, `/mage balance_report dark_blast`, `/mage balance_report divine_light`, `/mage balance_report freeze`.

## Step 3 — Fire Ball Level III Visual Isolation & Cost
- [ ] `/mage learn fire_ball`, set mana to `100`, cast L1 (costs `20`, leaves `80`), L2 (costs `25`, leaves `75`), L3 (costs `26`, leaves `74`).
- [ ] Visually compare **Fire Ball L1 and L2** orbs — confirm sizes look unchanged.
- [ ] Visually inspect **Fire Ball L3** in flight — confirm the **inner core orb** looks slightly tighter (~18% smaller) while the **outer ring**, glow, sparks, comet tail, smoke, impact explosion, and crater look **completely unchanged**.
- [ ] Confirm hit registration and TNT-style crater (`r=3.2`) work identically.
- [ ] Test editing `fx.fireballLevel3CoreScale` in `config/mage_arena.json` + `/mage reload` — confirm only L3 core changes size.

## Step 4 — DOOM Feel & Counters
- [ ] Cast DOOM L1 (`90` mana, `50.0s` CD) on a group of zombies — confirm strong pull inward + damage (`35 HP` total over 5s).
- [ ] Confirm DOOM L2 (`100` mana, `50.0s` CD) is castable at default `baseMax=100`.
- [ ] Confirm DOOM L3 (`115` mana, `40.0s` CD) pulls strongly in `10.5m` radius and deals `70 HP` total over 5s.
- [ ] Confirm **Bubble** still fully blocks DOOM pull & damage, and **Rock** pillars grant 75% resistance.
- [ ] Confirm friendly fire still applies (when PvP is enabled).

## Step 5 — Other Rebalanced Spells
- [ ] **Magic Missile L3:** 7 missiles still spiral/split smoothly, total damage `17.5 HP` (no longer outperforms Fire Ball L3 per mana).
- [ ] **Thunderbolt L3:** 3 staggered sky-bolts + fire ignition, `25 HP` per strike (`75 HP` max overlap).
- [ ] **Dark Blast L3:** costs `105` mana (down from `120`), pierces weak blocks with full `60 HP` beam.
- [ ] **Divine Light L2/L3:** costs `60 / 70` mana (down from `63 / 75`).
- [ ] **Freeze L1/L2/L3:** deals `5.0 / 7.5 / 10.0 HP`, still closes Worm Hole portals.

## Step 6 — Config Migration Check
- [ ] Drop an older `config/mage_arena.json` (with `doom.cooldownSeconds: 60.0`, `doom.damagePerSecond: 6.0`, `freeze.baseDamage: 4.0`, and no `balanceDefaultsVersion`) into `config/`, launch, and verify untouched defaults migrate to `50.0`, `7.0`, `5.0` while voice v5 defaults stay untouched.
- [ ] Verify custom user values (e.g. `doom.cooldownSeconds: 42.0`) are preserved on migration.

## Not Runtime-Tested Locally
The authoring sandbox has no JDK 25, Gradle, Minecraft runtime, or GitHub Actions remote. All compilation, JUnit (`SpellBalanceTest`, `DoomMathTest`, `ConfigValidatorTest`, etc.), GameTests (`S04FireBallGameTests`, `S09SpellsGameTests`, etc.), jar packaging, SHA-256 hash, and visual/playtest checks must run in CI and in-game.
