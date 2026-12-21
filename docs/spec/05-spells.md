# 05 — Spells (base = level I)

PvP note: damage to players only if the server `pvp` rule is on. Non-damaging effects (Polymorph, Pixie Dust, Divine Light) follow the "friends are affected" rule (Polymorph also hits friends).

## 5.1 Book spells

| Spell | Mana / CD | Base behaviour | Level II | Level III |
|---|---|---|---|---|
| **Fire Ball** | 20 / 5 s | Fast arcing fireball, glowing ring sprites around it. 16 HP direct + burn 5 s. Blast turns **sand and red sand within r=2.5 into glass**, ignites flammables, melts snow/ice, ignores obsidian/deepslate/bedrock. **Creeper hit = explosion power 8** (twice TNT's 4). TNT ignites instantly. Nether-native mobs immune. Boss takes 50% damage. Caster takes 70% less damage from own blast. | +range, 2nd ring, light shake, glass radius 3.4, Creeper power 10 | big rings, strong glow, strong shake, glass radius 4.4, Creeper power 12, cooldown x0.8 |
| **Freeze** | 25 / 8 s | Fast narrow ray. 4 dmg. Freezes any **non-boss** mob/player 4 s (no AI, no movement) and builds a **temporary ice cage** only in air blocks around the target, restored afterwards, no drops. Water adjacent turns to frosted ice temporarily. Fire Ball and Thunderbolt thaw instantly. **Zero effect on bosses.** | pulse r=3 freezes groups, 5 s | frost nova r=6, 6 s, ground frost |
| **Worm Hole** | 35 / 15 s after expiry | Say "worm": entrance portal; say "hole" (within 5 s): exit portal. Lasts 25 s, range 60 blocks. Anything passes (players, mobs, projectiles). Not allowed inside flag dungeons and Obsidian Fortress. Freeze (hit on a portal) closes it. | 40 s, range 120, projectiles pass | 60 s, range 250, allies get Speed on exit |
| **Magic Missile** | 15 / 6 s | No aiming. Auto-targets the nearest valid mob within 24 blocks (hostile mobs, mobs targeting you, bosses; players only with pvp on; never tamed pets, villagers or passive animals). Re-acquires at once when the target dies or leaves line of sight. Lifetime cap; with no target it flies forward along the look direction and expires. 3 independent homing dark missiles, 2 HP each (6 total). **No blast**: never explodes, never changes blocks, single-target damage only. Does not thaw ice. Blocked by Throwing Stone. | 5 independent homing missiles | One fused helix bolt of 7 missiles, aimed at the nearest valid target. With 2 or more valid targets in range it splits into up to 7 streams, one per target, after `splitDistance` (4 blocks, proposal); the nearest target gets the remainder. Each missile keeps its own damage (4 HP at III, spec 02 x2.0). |
| **Pixie Dust** | 30 / 12 s | Dust cloud around the caster: Speed I + Slow Falling 6 s, blinds nearby hostile mobs 2 s. | 10 s, trail heals allies | 3 s controlled hover (gravity off) |
| **Polymorph** | 45 / 25 s | Sheep-ifies the caster's surroundings r=5, 8 s (mobs and players incl. friends). Original model hidden, sheep model with same hitbox. Damage breaks it. Transformed player can still use the book. **Bosses immune.** | r=8, 12 s | r=12, break-on-hit delay 1 s |
| **Sticky Tongue** | 20 / 10 s | Tongue pulls the target toward you, range 15. Works with Freeze / Boinger. **Bosses are not pulled.** | range 22, pulls dropped items, disarms mob-held items | range 30, **grapples to blocks** (swing) |
| **Dragon's Breath** | 40 / 18 s | Purple cone for 2 s, ~10 HP total in ticks, leaves lingering cloud 4 s. | 3 s, wider | 4 s, damage pool lingers |

## 5.2 Torn Page spells (scroll once, or bound permanently)

| Spell | Mana (bound) / CD | Base behaviour |
|---|---|---|
| **Thunderbolt** | 60 / 20 s | Real `LightningBolt` at target spot. ~20 HP. Charges Creepers, villager->witch, pig->zombified piglin (vanilla rules). Thaws Freeze. Blocked by roofs. |
| **Dark Blast** | 80 / 25 s | Long narrow beam, pierces mobs and weak blocks (not obsidian/bedrock), ~30 HP, knocks the caster back. |
| **Wisp** | 25 / 25 s | Slow light flame that seeks the nearest living target in a big radius and marks it Glowing for 30 s. |
| **Rock** | 35 / 25 s | Stone pillar 3x3x6 erupts at target, climbable, lasts 25 s, shatters faster if hit. Lifts mobs above it. |
| **Divine Light** | 50 / 40 s | Beam from the sky r=4, heals 12 HP to everyone inside (enemies too; undead are hurt instead), blinds the caster 2 s. |
| **Blink** | 20 / 10 s | Teleport 12 blocks along look direction, passes walls/floors, near-silent, green-grey smoke. |
| **DOOM** | 90 / 60 s | Black-hole hazard 5 s pulls and hurts everything inside (friendly fire). Bubble and Rock resist it. Level cap on cooldown reduction 50%. |
| **Bubble** | 55 / 40 s | Protective sphere around the caster 8 s absorbing damage and DOOM. |

Bound page spells scale with levels II/III: Thunderbolt (multi-strike), Dark Blast (thicker beam), Wisp (tracks several), Rock (several pillars), Divine Light (wider), Blink (longer, two hops), DOOM (stronger pull, bigger), Bubble (longer, reflects projectiles).
