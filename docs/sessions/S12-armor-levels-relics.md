# S12 — Arcane armor, spell-level upgrades, relics
**Read:** spec 08 (armor, relics), 02 (2.3, 2.4), 12 (rank formula parts).

## Tasks
- **Arcane Altar** block (also job block for the Arcane Wizard in S14): upgrade each armor piece Tier I–V with the cost table and flag unlocks (II Flag 1, III Flag 2, IV Flag 4, V Flag 5), minimum base armor per tier.
- Arcane Rank = sum of tiers (0–20): +5 max mana per point (max 200), +3% spell damage (max +60%), +2% area (max +40%), glow layer + particles per 5 rank points, Fire Ball Creeper power bonus hook.
- **Binding Table** block: bind Torn Pages permanently (3 pages first time), upgrade spell levels (II = 2 pages + 8 Mana Dust, III = 4 pages + 24 Mana Dust + 1 Arcane Core). Fruit route: eating Spell Essence Fruit (3 for II, 6 for III) upgrades that spell's school. Level-up FX + chat message.
- **Relics**: all 8 relics with their effects, Book socket UI (2 sockets, second unlocks after Flag 3 via a progress flag), equip/unequip, effect application and clean removal.
- Caps enforced (damage x4, mana 200, cooldown floor x0.5).
- `/mage balance_report` prints effective stats of the held spell, armor rank and relic effects.

## Acceptance
Full craft-and-upgrade loop in survival with numbers from config; relic effects verified one by one.
