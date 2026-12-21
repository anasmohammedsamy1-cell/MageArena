# 02 — Core systems

## 2.1 Mana
- Base max mana 100. Regeneration 3 mana/s 🔧. Stored on the player; HUD bar (small, bottom-left of hotbar).
- Max mana bonus from armor (see 08) up to 200. Mana Storms double regeneration.
- Insufficient mana: spell **fizzles** (small smoke puff + dull sound at the book) and the player gets a chat message. No cooldown is consumed on a fizzle.
- Learned spells and levels are never lost on death.

## 2.2 Cooldowns
Per spell, independent. Cooldown remaining is shown on the book page glow (page dims and re-lights when ready).

## 2.3 Spell levels I–III (per spell)
Level I = first activation (learning). Level II and III are upgrades. Two upgrade routes, either is enough:
- **Eat Spell Essence Fruit** of that spell's school: II = 3 fruit 🔧, III = 6 fruit 🔧. Fruits: Ember Berry (fire), Frostbloom (ice), Voidcap (portal/teleport), Stormleaf (lightning/dark), Dawnpetal (light/heal), Stonebud (rock/earth), Wildroot (nature/polymorph/tongue/pixie). Wild-found in matching structures/biomes (rare), farmable slowly (low growth rate, needs Mana Dust as fertilizer).
- **Binding Table** (new block): merge Torn Pages of the same spell + Mana Dust into the Book. II = 2 pages + 8 Mana Dust 🔧. III = 4 pages + 24 Mana Dust + 1 Arcane Core 🔧.

Multipliers (applied to the spell's base values):

| Level | Damage | Area/Range | Mana cost | Cooldown | Presentation |
|---|---|---|---|---|---|
| I | x1.0 | x1.0 | x1.0 | x1.0 | base effect |
| II | x1.5 | x1.35 | x1.25 | x1.0 | extra ring + light screen shake + more particles |
| III | x2.0 | x1.75 | x1.5 | x0.8 | bigger rings, stronger glow, stronger shake, widest area |

Total damage multiplier from levels + armor + co-op is capped at x4 🔧. Explosion power cap 16 🔧. Cooldown multiplier floor x0.5.

## 2.4 Torn Pages (Scroll spells)
Found as loot / Gnome trades. A page in inventory can be used **once** as a scroll (cast by voice while holding it in the book's "scroll slot", no mana cost, level I, consumed) or **bound** permanently at the Binding Table (3 pages of the same spell the first time 🔧). Bound page spells behave like Book spells (mana, levels, cooldown). Pity system: every 6th Gnome trade without a new page type guarantees a page the player lacks.

The Spell Book holds all learned spells (no loadout limit).

## 2.5 Spell unlock sources (🔧, keeps Mage Arena's "earn it in order" feel)

| Spell | Source |
|---|---|
| Fire Ball | starter (crafting the Spell Book) |
| Magic Missile | advancement "Apprentice" (cast Fire Ball 10 times) gives a Spell Orb |
| Freeze | Flag 1 chest (Hollow Titan Oak) |
| Sticky Tongue | Flag 2 chest (Sunken Toad Temple) |
| Worm Hole | Flag 3 chest (Crystal Cathedral) |
| Dragon's Breath | Flag 4 chest (Lava Castle) |
| Pixie Dust | Spore Warren boss chest |
| Polymorph | Obsidian Fortress vault |
| Thunderbolt, Rock | Storm Citadel chests |
| Dark Blast, Wisp | Lava Castle / Obsidian Fortress / Shadow Wizard drops |
| Divine Light, Bubble | Crystal Cathedral, Arcane Library |
| Blink | Gnome trades, Storm Citadel |
| DOOM | Lich drop (rare), final flag only |

A Spell Orb teaches that spell instantly (Book spells). Page spells come as Torn Pages.
