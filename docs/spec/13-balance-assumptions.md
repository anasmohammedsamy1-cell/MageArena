# 13 — Balance rules and assumptions

## Balance rules
1. Anything strong costs real effort; anything cheap is weak. Level III and Tier V require late dungeons and Netherite.
2. Hard caps: damage x4, explosion power 16, mana 200, cooldown multiplier floor x0.5.
3. Soft pacing targets (playtest): Flag 1 ~45–60 min, then roughly 1–2 hours per flag; full completion ~8–10 hours.
4. No exploit loops: Ghast once/day/player, Gnome pity bounded, fruit farming slow.
5. All numbers in config. Include a `/mage balance_report` dev command that prints effective stats of the held spell and the registered tunables.

| Flag | Approx. time | Armor tier available | Expected spell levels |
|---|---|---|---|
| 1 | 45–60 min | I (II unlocks) | I |
| 2 | +1 h | II (III unlocks) | I–II |
| 3 | +1 h | III | II |
| 4 (Nether) | +1.5 h | III (IV unlocks) | II |
| 5 | +2 h | IV (V unlocks) | II–III |

## Assumptions to confirm (log answers in CONTEXT.md)
- Dungeon reset rule (11.2.6) and per-player chests.
- Only one Nether flag (Flag 4); config supports two.
- Mod mobs spawn naturally via spawn tables; flag-dungeon chambers still use scripted waves.
- No spell loadout limit.
- Spell unlock sources table (02) is a proposal.
